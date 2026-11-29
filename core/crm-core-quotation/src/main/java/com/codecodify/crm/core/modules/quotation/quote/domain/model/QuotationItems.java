package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 报价单产品明细一等公民领域集合：
 * 守护“一张报价单至少包含一条产品明细且同一产品不能重复出现”的不变量，
 * 并内聚计算货值小计之和（{@link #itemsTotalAmount()}）与是否存在任一行低于底价红线（{@link #hasAnyBelowFloorPrice()}）。
 */
public final class QuotationItems {

    private final List<QuotationItem> items;

    private QuotationItems(List<QuotationItem> items) {
        this.items = items;
    }

    public static QuotationItems of(List<QuotationItem> rawItems) {
        if (rawItems == null || rawItems.isEmpty()) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_ITEMS_REQUIRED);
        }
        Set<Long> seenProducts = new HashSet<>();
        for (QuotationItem item : rawItems) {
            Objects.requireNonNull(item, "QuotationItem 不能为空");
            if (!seenProducts.add(item.productId())) {
                throw new BusinessException(QuotationErrorCodes.QUOTATION_ITEM_DUPLICATE_PRODUCT);
            }
        }
        return new QuotationItems(List.copyOf(rawItems));
    }

    public List<QuotationItem> asList() {
        return items;
    }

    /** 汇总全部报价产品明细的 totalPrice。 */
    public BigDecimal itemsTotalAmount() {
        BigDecimal sum = BigDecimal.ZERO.setScale(QuotationTermsAndPricing.MONEY_SCALE, RoundingMode.HALF_UP);
        for (QuotationItem item : items) {
            sum = sum.add(item.totalPrice());
        }
        return sum;
    }

    /** 判断是否存在任一行产品的拟报单价低于该产品的底价红线。 */
    public boolean hasAnyBelowFloorPrice() {
        return items.stream().anyMatch(QuotationItem::belowFloorPrice);
    }

    /** 判断是否存在任一行产品的采购数量低于该产品的起订量 MOQ。 */
    public boolean hasAnyBelowMoq() {
        return items.stream().anyMatch(QuotationItem::belowMoq);
    }
}
