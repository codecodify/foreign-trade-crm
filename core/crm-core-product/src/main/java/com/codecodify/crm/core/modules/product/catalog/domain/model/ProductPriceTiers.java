package com.codecodify.crm.core.modules.product.catalog.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * 产品数量价格阶梯一等公民领域集合：
 * 内聚封装同一产品下多条数量价格阶梯的排序、区间无重叠校验、单价随数量单调不增校验，
 * 以及根据采购数量自动匹配阶梯单价的核心领域规则。
 */
public final class ProductPriceTiers {

    public static final int MAX_TIER_COUNT = 20;
    private static final ProductPriceTiers EMPTY = new ProductPriceTiers(List.of());

    private final List<PriceTier> tiers;

    private ProductPriceTiers(List<PriceTier> sortedTiers) {
        this.tiers = sortedTiers;
    }

    public static ProductPriceTiers empty() {
        return EMPTY;
    }

    /**
     * 构造并校验数量价格阶梯集合：
     * 按 minQuantity 升序排列，校验区间不重叠，且高数量阶梯的单价不得高于低数量阶梯的单价。
     */
    public static ProductPriceTiers of(Collection<PriceTier> rawTiers) {
        if (rawTiers == null || rawTiers.isEmpty()) {
            return EMPTY;
        }
        if (rawTiers.size() > MAX_TIER_COUNT) {
            throw new InvalidParameterException("单个产品最多配置 " + MAX_TIER_COUNT + " 条数量价格阶梯");
        }
        List<PriceTier> sorted = rawTiers.stream()
                .sorted(Comparator.comparingInt(PriceTier::minQuantity))
                .toList();

        for (int i = 1; i < sorted.size(); i++) {
            PriceTier prev = sorted.get(i - 1);
            PriceTier curr = sorted.get(i);
            // 前序阶梯若未设上限（无穷大）或其上限 >= 当前阶梯起始数量，则区间重叠
            if (prev.maxQuantity() == null || prev.maxQuantity() >= curr.minQuantity()) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_TIER_RANGE_OVERLAP);
            }
            // 高数量阶梯的单价不得高于低数量阶梯的单价
            if (curr.unitPrice().compareTo(prev.unitPrice()) > 0) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_TIER_PRICE_NOT_MONOTONIC);
            }
        }
        return new ProductPriceTiers(List.copyOf(sorted));
    }

    /**
     * 根据采购数量匹配阶梯销售单价；若未配置阶梯或未命中任何阶梯区间，则回退产品基准销售单价。
     */
    public BigDecimal resolveUnitPrice(int quantity, BigDecimal fallbackBasePrice) {
        if (quantity < 1) {
            throw new InvalidParameterException("采购数量 quantity 必须大于等于 1");
        }
        for (PriceTier tier : tiers) {
            if (tier.matches(quantity)) {
                return tier.unitPrice();
            }
        }
        return ProductPricing.scaleMoney(fallbackBasePrice);
    }

    public List<PriceTier> asList() {
        return tiers;
    }

    public boolean isEmpty() {
        return tiers.isEmpty();
    }
}
