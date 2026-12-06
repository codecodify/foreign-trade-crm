package com.codecodify.crm.core.modules.product.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.catalog.application.ProductApplicationService;
import com.codecodify.crm.core.modules.product.catalog.application.dto.PriceTierCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCreateCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceEvaluationView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.category.domain.model.CategoryStatus;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import com.codecodify.crm.core.modules.product.support.audit.ProductAuditOperatorResolver;
import com.codecodify.crm.core.modules.product.support.transaction.ProductWriteTransactions;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.lang.reflect.Constructor;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * {@link ProductApplicationService} 底价/成本价权限隔离与报价阶梯试算单元测试。
 */
class ProductAndCategoryApplicationServiceTest {

    private static final Instant NOW = Instant.parse("2026-11-22T12:00:00Z");

    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final ProductQueryPort productQueries = mock(ProductQueryPort.class);
    private final ProductCategoryRepository categoryRepository = mock(ProductCategoryRepository.class);
    private final ProductCategoryQueryPort categoryQueries = mock(ProductCategoryQueryPort.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private ProductApplicationService productService;

    @BeforeEach
    void setUp() throws Exception {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new ProductWriteTransactions(tm);
        ProductAuditOperatorResolver operatorResolver = () -> 10L;

        Class<?> guardClass = Class.forName(
                "com.codecodify.crm.core.modules.product.catalog.application.ProductPriceAccessGuard");
        Constructor<?> guardCtor = guardClass.getDeclaredConstructor(
                ProductCategoryRepository.class, PermissionChecker.class);
        guardCtor.setAccessible(true);
        Object priceGuard = guardCtor.newInstance(categoryRepository, permissionChecker);

        Class<?> importerClass = Class.forName(
                "com.codecodify.crm.core.modules.product.catalog.application.ProductCsvImporter");
        Constructor<?> importerCtor = importerClass.getDeclaredConstructor();
        importerCtor.setAccessible(true);
        Object csvImporter = importerCtor.newInstance();

        Constructor<ProductApplicationService> serviceCtor =
                (Constructor<ProductApplicationService>) ProductApplicationService.class.getDeclaredConstructors()[0];
        serviceCtor.setAccessible(true);
        productService = serviceCtor.newInstance(
                productRepository, productQueries, categoryQueries, List.of(),
                priceGuard, csvImporter, operatorResolver, writeTransactions, clock);

        when(categoryRepository.lockById(100L)).thenReturn(Optional.of(
                ProductCategory.restore(100L, 0L, "0", "光伏组件", "SOLAR", 10L, 1, CategoryStatus.ENABLED)));
        when(categoryQueries.getCategories(any())).thenReturn(List.of(
                new ProductCategoryView(100L, 0L, "0", "光伏组件", "SOLAR", 10L, "张主管", 1, 0, NOW)));
    }

    @Test
    void masksFloorAndCostPriceWhenUserLacksViewCostPermissionAndBlocksUnauthorizedEdit() {
        ProductView stored = new ProductView(
                5001L, "SP-550W", "550W 单晶光伏板", "550W Mono Solar Panel",
                100L, null, "PCS", 50, "2278x1134x35mm", "8541430000", "USD",
                new BigDecimal("68.0000"), new BigDecimal("60.0000"), new BigDecimal("52.0000"),
                0, "主力出口型号", List.of(), NOW);
        when(productQueries.getProduct(5001L)).thenReturn(Optional.of(stored));
        when(productQueries.findPriceTiersByProductIds(any())).thenReturn(Map.of(
                5001L, List.of(new ProductPriceTierView(1L, 5001L, 100, 499, new BigDecimal("65.0000")))));

        // 1. 普通业务员无 product:price:view-cost 权限：查看产品详情时 floorPrice 与 costPrice 自动隐藏为 null
        when(permissionChecker.hasPermission("product:price:view-cost")).thenReturn(false);
        ProductView maskedView = productService.getProduct(5001L);
        assertThat(maskedView.basePrice()).isEqualByComparingTo("68.0000");
        assertThat(maskedView.floorPrice()).isNull();
        assertThat(maskedView.costPrice()).isNull();
        assertThat(maskedView.priceTiers()).hasSize(1);

        // 无权限用户尝试新建带 floorPrice 的产品时被拒绝（1005002007）
        assertThatThrownBy(() -> productService.createProduct(new ProductCreateCommand(
                "SP-600W", "600W 组件", null, 100L, "PCS", 50, null, null, "USD",
                new BigDecimal("75.00"), new BigDecimal("65.00"), null, 0, null, List.of())))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.PRODUCT_COST_PRICE_FORBIDDEN.code());

        // 2. 主管/老板/财务拥有 product:price:view-cost 权限：可查看完整底价与成本价
        when(permissionChecker.hasPermission("product:price:view-cost")).thenReturn(true);
        ProductView fullView = productService.getProduct(5001L);
        assertThat(fullView.floorPrice()).isEqualByComparingTo("60.0000");
        assertThat(fullView.costPrice()).isEqualByComparingTo("52.0000");
    }

    @Test
    void evaluatesQuotePriceAgainstTierMoqAndFloorPriceWithoutExposingFloorAmount() {
        ProductView stored = new ProductView(
                5001L, "SP-550W", "550W 单晶光伏板", "550W Mono Solar Panel",
                100L, null, "PCS", 50, null, null, "USD",
                new BigDecimal("68.0000"), new BigDecimal("60.0000"), new BigDecimal("52.0000"),
                0, null, List.of(), NOW);
        when(productQueries.getProduct(5001L)).thenReturn(Optional.of(stored));
        when(productQueries.listPriceTiersByProductId(5001L)).thenReturn(List.of(
                new ProductPriceTierView(1L, 5001L, 50, 199, new BigDecimal("66.0000")),
                new ProductPriceTierView(2L, 5001L, 200, null, new BigDecimal("62.0000"))));

        // 采购 20 件（低于 MOQ 50），拟报单价 58.00（低于底价 60.00）
        ProductPriceEvaluationView lowQuote = productService.evaluateQuotePrice(
                5001L, 20, new BigDecimal("58.00"));
        assertThat(lowQuote.belowMoq()).isTrue();
        assertThat(lowQuote.belowFloorPrice()).isTrue();
        assertThat(lowQuote.recommendedUnitPrice()).isEqualByComparingTo("68.0000");

        // 采购 300 件（满足 MOQ 50，命中 200+ 阶梯价 62.00），拟报单价 61.50（高于底价 60.00）
        ProductPriceEvaluationView validQuote = productService.evaluateQuotePrice(
                5001L, 300, new BigDecimal("61.50"));
        assertThat(validQuote.belowMoq()).isFalse();
        assertThat(validQuote.belowFloorPrice()).isFalse();
        assertThat(validQuote.recommendedUnitPrice()).isEqualByComparingTo("62.0000");
    }
}
