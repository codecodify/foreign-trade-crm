package com.codecodify.crm.core.modules.product.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.catalog.domain.model.PriceTier;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPriceTiers;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPricing;
import com.codecodify.crm.core.modules.product.category.domain.model.CategoryStatus;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link ProductPricing}、{@link ProductPriceTiers} 与 {@link ProductCategory} 领域模型单元测试。
 */
class ProductDomainAndPricingTest {

    @Test
    void productPricingEnforcesThreeLevelPriceInvariantAndFloorPriceCheck() {
        ProductPricing pricing = new ProductPricing(
                "usd",
                new BigDecimal("15.50"),
                new BigDecimal("12.00"),
                new BigDecimal("9.80"));
        assertThat(pricing.currency()).isEqualTo("USD");
        assertThat(pricing.basePrice()).isEqualByComparingTo("15.5000");
        assertThat(pricing.floorPrice()).isEqualByComparingTo("12.0000");
        assertThat(pricing.costPrice()).isEqualByComparingTo("9.8000");

        assertThat(pricing.isBelowFloorPrice(new BigDecimal("11.99"))).isTrue();
        assertThat(pricing.isBelowFloorPrice(new BigDecimal("12.00"))).isFalse();
        assertThat(pricing.isBelowFloorPrice(new BigDecimal("13.50"))).isFalse();

        // 底价高于基准销售价 -> 拒绝
        assertThatThrownBy(() -> new ProductPricing(
                "USD", new BigDecimal("10.00"), new BigDecimal("10.01"), new BigDecimal("8.00")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED.code());

        // 成本价高于底价 -> 拒绝
        assertThatThrownBy(() -> new ProductPricing(
                "USD", new BigDecimal("15.00"), new BigDecimal("12.00"), new BigDecimal("12.50")))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED.code());
    }

    @Test
    void productPriceTiersRejectOverlappingRangesAndIncreasingPricesAndResolveTierByQuantity() {
        ProductPriceTiers tiers = ProductPriceTiers.of(List.of(
                new PriceTier(null, 500, null, new BigDecimal("11.80")),
                new PriceTier(null, 100, 499, new BigDecimal("12.50")),
                new PriceTier(null, 10, 99, new BigDecimal("14.00"))));

        // 未达最低阶梯（<10）回退基准销售价 15.50
        BigDecimal base = new BigDecimal("15.5000");
        assertThat(tiers.resolveUnitPrice(5, base)).isEqualByComparingTo("15.5000");
        assertThat(tiers.resolveUnitPrice(10, base)).isEqualByComparingTo("14.0000");
        assertThat(tiers.resolveUnitPrice(250, base)).isEqualByComparingTo("12.5000");
        assertThat(tiers.resolveUnitPrice(1000, base)).isEqualByComparingTo("11.8000");

        // 数量区间重叠 [100..499] 与 [400..999] -> 抛 PRODUCT_TIER_RANGE_OVERLAP
        assertThatThrownBy(() -> ProductPriceTiers.of(List.of(
                new PriceTier(null, 100, 499, new BigDecimal("12.50")),
                new PriceTier(null, 400, 999, new BigDecimal("11.80")))))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.PRODUCT_TIER_RANGE_OVERLAP.code());

        // 高数量阶梯单价反高于低数量阶梯单价 -> 抛 PRODUCT_TIER_PRICE_NOT_MONOTONIC
        assertThatThrownBy(() -> ProductPriceTiers.of(List.of(
                new PriceTier(null, 100, 499, new BigDecimal("12.00")),
                new PriceTier(null, 500, 999, new BigDecimal("12.50")))))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.PRODUCT_TIER_PRICE_NOT_MONOTONIC.code());
    }

    @Test
    void productCategoryDetectsCycleOnMoveToSelfOrDescendant() {
        ProductCategory cat = ProductCategory.restore(
                1001L, 0L, "0", "光伏组件", "SOLAR-PANEL", 10L, 1, CategoryStatus.ENABLED);

        assertThatThrownBy(() -> cat.moveToParent(1001L, "0"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.CATEGORY_CYCLE_DETECTED.code());

        assertThatThrownBy(() -> cat.moveToParent(2002L, "0,1001,1005"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(ProductErrorCodes.CATEGORY_CYCLE_DETECTED.code());
    }
}
