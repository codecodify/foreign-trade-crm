package com.codecodify.crm.core.modules.product.catalog.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.api.ProductReferenceDeleteGuard;
import com.codecodify.crm.core.modules.product.catalog.application.dto.PriceTierCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCreateCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportCommitCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportError;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportPreviewView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportResultView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportRowData;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageQuery;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceEvaluationView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductUpdateCommand;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.model.PriceTier;
import com.codecodify.crm.core.modules.product.catalog.domain.model.Product;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPriceTiers;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPricing;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductStatus;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.support.audit.ProductAuditOperatorResolver;
import com.codecodify.crm.core.modules.product.support.transaction.ProductWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 外贸产品档案与数量价格阶梯应用服务：
 * 负责产品增删改查、数量阶梯定价维护、底价与成本价权限隐藏（product:price:view-cost），
 * 以及报价单价试算与低于底价/MOQ 判定。
 */
@Service
@RequiredArgsConstructor
public class ProductApplicationService {

    private final ProductRepository productRepository;
    private final ProductQueryPort productQueries;
    private final ProductCategoryQueryPort categoryQueries;
    private final List<ProductReferenceDeleteGuard> deleteGuards;
    private final ProductPriceAccessGuard priceAccessGuard;
    private final ProductCsvImporter csvImporter;
    private final ProductAuditOperatorResolver operatorResolver;
    private final ProductWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建外贸产品档案（可同时写入数量价格阶梯）。 */
    public long createProduct(ProductCreateCommand command) {
        Objects.requireNonNull(command, "ProductCreateCommand 不能为空");
        priceAccessGuard.assertCanEditCostOrFloorPriceIfSupplied(
                command.floorPrice() != null || command.costPrice() != null);

        ProductPricing pricing = new ProductPricing(
                command.currency(),
                command.basePrice(),
                command.floorPrice(),
                command.costPrice());
        ProductStatus status = ProductStatus.fromCodeOrDefault(command.status());
        ProductPriceTiers priceTiers = toDomainTiers(command.priceTiers());
        Product product = Product.create(
                command.sku(),
                command.name(),
                command.nameEn(),
                command.categoryId(),
                command.unit(),
                command.moq(),
                command.spec(),
                command.hsCode(),
                pricing,
                status,
                command.remark());

        return writeTransactions.required(() -> {
            priceAccessGuard.lockAndValidateEnabledCategory(product.categoryId());
            if (productRepository.existsBySku(product.sku(), null)) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_SKU_DUPLICATE);
            }
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            long productId;
            try {
                productId = productRepository.create(product, operator, now);
            } catch (DuplicateKeyException _) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_SKU_DUPLICATE);
            }
            if (!priceTiers.isEmpty()) {
                productRepository.replacePriceTiers(productId, priceTiers, operator, now);
            }
            return productId;
        });
    }

    /** 局部更新产品基础信息与三级价格体系。 */
    public boolean updateProduct(ProductUpdateCommand command) {
        Objects.requireNonNull(command, "ProductUpdateCommand 不能为空");
        priceAccessGuard.assertCanEditCostOrFloorPriceIfSupplied(
                command.floorPrice().supplied() || command.costPrice().supplied());

        return writeTransactions.required(() -> {
            if (command.categoryId().supplied() && command.categoryId().orElseNull() != null) {
                priceAccessGuard.lockAndValidateEnabledCategory(command.categoryId().orElseNull());
            }
            Product product = productRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND));

            product.update(
                    command.sku(),
                    command.name(),
                    command.nameEn(),
                    command.categoryId(),
                    command.unit(),
                    command.moq(),
                    command.spec(),
                    command.hsCode(),
                    command.currency(),
                    command.basePrice(),
                    command.floorPrice(),
                    command.costPrice(),
                    command.status(),
                    command.remark());

            if (product.changes().contains(Product.Change.SKU)
                    && productRepository.existsBySku(product.sku(), product.persistedId())) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_SKU_DUPLICATE);
            }

            if (!product.changes().isEmpty()) {
                try {
                    if (!productRepository.update(product, operatorResolver.resolve(), clock.instant())) {
                        throw new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND);
                    }
                } catch (DuplicateKeyException _) {
                    throw new BusinessException(ProductErrorCodes.PRODUCT_SKU_DUPLICATE);
                }
            }
            return true;
        });
    }

    /** 整组替换指定产品的数量价格阶梯。 */
    public void replacePriceTiers(long productId, List<PriceTierCommand> tierCommands) {
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        ProductPriceTiers priceTiers = toDomainTiers(tierCommands);
        writeTransactions.required(() -> {
            productRepository.lockById(productId)
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND));
            productRepository.replacePriceTiers(
                    productId, priceTiers, operatorResolver.resolve(), clock.instant());
        });
    }

    /** 逻辑删除产品及其名下价格阶梯（加锁检查无下游业务单据引用）。 */
    public void deleteProduct(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            productRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND));
            if (deleteGuards.stream().anyMatch(guard -> guard.hasActiveReferenceForUpdate(id))) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_REFERENCED_BY_BIZ);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!productRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND);
            }
        });
    }

    /** 查询单个产品详情（按当前登录用户是否拥有 product:price:view-cost 决定是否隐藏底价与成本价）。 */
    @Transactional(readOnly = true)
    public ProductView getProduct(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ProductView raw = productQueries.getProduct(id)
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND));
        return enrichAndFilterPrices(List.of(raw), priceAccessGuard.canViewOrEditCostPrice()).getFirst();
    }

    /** 分页查询产品列表（支持按分类及子孙分类筛选，并按权限隐藏底价与成本价）。 */
    @Transactional(readOnly = true)
    public ProductPageView getProductPage(ProductPageQuery query) {
        ProductPageQuery effective = query == null ? ProductPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            ProductStatus.fromCode(effective.status());
        }
        Set<Long> categoryIds = effective.categoryId() == null
                ? Set.of()
                : categoryQueries.findSelfAndDescendantIds(effective.categoryId());
        ProductPageView page = productQueries.getProductPage(effective, categoryIds);
        if (page.items().isEmpty()) {
            return page;
        }
        return new ProductPageView(
                page.total(),
                enrichAndFilterPrices(page.items(), priceAccessGuard.canViewOrEditCostPrice()));
    }

    /**
     * 评估指定产品在给定采购数量与拟报单价下的阶梯建议价、是否低于 MOQ 以及是否低于底价。
     * 该方法对无 product:price:view-cost 权限的业务员同样可用，只返回布尔判断结论而不暴露底价数值。
     */
    @Transactional(readOnly = true)
    public ProductPriceEvaluationView evaluateQuotePrice(
            long productId,
            int quantity,
            BigDecimal quotedUnitPrice) {
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (quantity < 1) {
            throw new InvalidParameterException("quantity 必须大于等于 1");
        }
        if (quotedUnitPrice == null || quotedUnitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidParameterException("quotedUnitPrice 必须为非负金额");
        }
        ProductView raw = productQueries.getProduct(productId)
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.PRODUCT_NOT_FOUND));
        ProductStatus.fromCode(raw.status()).assertEnabledForQuote();

        ProductPricing pricing = new ProductPricing(
                raw.currency(), raw.basePrice(), raw.floorPrice(), raw.costPrice());
        List<PriceTier> tiers = productQueries.listPriceTiersByProductId(productId).stream()
                .map(t -> new PriceTier(t.id(), t.minQuantity(), t.maxQuantity(), t.unitPrice()))
                .toList();
        ProductPriceTiers domainTiers = ProductPriceTiers.of(tiers);

        BigDecimal recommendedPrice = domainTiers.resolveUnitPrice(quantity, pricing.basePrice());
        BigDecimal scaledQuoted = ProductPricing.scaleMoney(quotedUnitPrice);
        boolean belowMoq = quantity < raw.moq();
        boolean belowFloor = pricing.isBelowFloorPrice(scaledQuoted);

        return new ProductPriceEvaluationView(
                raw.id(),
                raw.sku(),
                pricing.currency(),
                quantity,
                raw.moq(),
                belowMoq,
                recommendedPrice,
                scaledQuoted,
                belowFloor);
    }

    /** 下载产品批量导入 CSV 模板字节流（UTF-8 BOM）。 */
    public byte[] downloadCsvImportTemplate() {
        return csvImporter.templateBytes();
    }

    /** 解析并逐行预校验上传的产品 CSV 文件（含分类匹配、SKU 去重与底价/成本价权限校验）。 */
    @Transactional(readOnly = true)
    public ProductCsvImportPreviewView previewCsvImport(byte[] rawBytes) {
        return csvImporter.preview(rawBytes, categoryQueries, productQueries, priceAccessGuard);
    }

    /** 逐行提交确认导入的产品记录（每行独立写事务，单行失败不影响其余已成功行）。 */
    public ProductCsvImportResultView commitCsvImport(ProductCsvImportCommitCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        int importedCount = 0;
        List<ProductCsvImportError> failures = new ArrayList<>();
        for (ProductCsvImportRowData row : command.rows()) {
            if (row == null) {
                failures.add(new ProductCsvImportError(0, "行数据", "导入行不能为空"));
                continue;
            }
            try {
                this.createProduct(csvImporter.toCreateCommand(row));
                importedCount++;
            } catch (BusinessException | InvalidParameterException ex) {
                failures.add(new ProductCsvImportError(row.rowNo(), "导入失败", ex.getMessage()));
            }
        }
        return new ProductCsvImportResultView(
                command.rows().size(),
                importedCount,
                failures.size(),
                failures);
    }

    /** 供跨模块 ProductApi 按主键查询产品（含价格阶梯）。 */
    @Transactional(readOnly = true)
    public Optional<ProductView> getProductRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return productQueries.getProduct(id)
                .map(v -> enrichAndFilterPrices(List.of(v), true).getFirst());
    }

    /**
     * 供跨模块 ProductApi 在下游模块的写事务内按产品 ID 升序逐个对产品行加排他锁（先锁产品行、再写明细）。
     * 要求调用方已开启写事务，否则加锁没有意义，直接拒绝。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Map<Long, ProductView> lockProductsRaw(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, ProductView> lockedProducts = new LinkedHashMap<>();
        List<Long> orderedIds = productIds.stream().filter(Objects::nonNull).distinct().sorted().toList();
        for (Long productId : orderedIds) {
            productQueries.lockProduct(productId)
                    .ifPresent(v -> lockedProducts.put(productId,
                            enrichAndFilterPrices(List.of(v), true).getFirst()));
        }
        return Map.copyOf(lockedProducts);
    }

    /** 供跨模块 ProductApi 批量查询产品（含价格阶梯）。 */
    @Transactional(readOnly = true)
    public List<ProductView> getProductsRaw(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<ProductView> rawList = productQueries.getProducts(ids);
        return enrichAndFilterPrices(rawList, true);
    }

    /** 供跨模块 ProductApi 按 SKU 查询产品（含价格阶梯）。 */
    @Transactional(readOnly = true)
    public Optional<ProductView> getProductBySkuRaw(String sku) {
        if (sku == null || sku.isBlank()) {
            return Optional.empty();
        }
        String normalized = Product.normalizeAndValidateSku(sku);
        return productQueries.getProductBySku(normalized)
                .map(v -> enrichAndFilterPrices(List.of(v), true).getFirst());
    }

    private List<ProductView> enrichAndFilterPrices(List<ProductView> rawViews, boolean canViewCostPrice) {
        if (rawViews.isEmpty()) {
            return List.of();
        }
        Set<Long> productIds = new HashSet<>();
        Set<Long> categoryIds = new HashSet<>();
        for (ProductView view : rawViews) {
            productIds.add(view.id());
            categoryIds.add(view.categoryId());
        }
        Map<Long, String> categoryNames = categoryIds.isEmpty()
                ? Map.of()
                : categoryQueries.getCategories(categoryIds).stream()
                .collect(Collectors.toMap(ProductCategoryView::id, ProductCategoryView::name));
        Map<Long, List<ProductPriceTierView>> tiersByProduct =
                productQueries.findPriceTiersByProductIds(productIds);

        return rawViews.stream()
                .map(v -> v.withEnrichmentAndPriceMask(
                        categoryNames.get(v.categoryId()),
                        tiersByProduct.getOrDefault(v.id(), List.of()),
                        canViewCostPrice))
                .toList();
    }

    private static ProductPriceTiers toDomainTiers(List<PriceTierCommand> commands) {
        if (commands == null || commands.isEmpty()) {
            return ProductPriceTiers.empty();
        }
        List<PriceTier> list = commands.stream()
                .map(c -> new PriceTier(null, c.minQuantity(), c.maxQuantity(), c.unitPrice()))
                .toList();
        return ProductPriceTiers.of(list);
    }
}
