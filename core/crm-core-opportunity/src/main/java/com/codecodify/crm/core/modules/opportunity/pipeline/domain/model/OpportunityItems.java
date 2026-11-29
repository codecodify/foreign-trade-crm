package com.codecodify.crm.core.modules.opportunity.pipeline.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * 商机意向产品明细一等公民领域集合：
 * 守护“同一商机下不能包含重复 productId”的不变量，并内聚明细总金额汇总计算。
 */
public final class OpportunityItems {

    private static final OpportunityItems EMPTY = new OpportunityItems(List.of());

    private final List<OpportunityItem> items;

    private OpportunityItems(List<OpportunityItem> items) {
        this.items = items;
    }

    public static OpportunityItems empty() {
        return EMPTY;
    }

    public static OpportunityItems of(List<OpportunityItem> rawItems) {
        if (rawItems == null || rawItems.isEmpty()) {
            return EMPTY;
        }
        Set<Long> seenProducts = new HashSet<>();
        for (OpportunityItem item : rawItems) {
            Objects.requireNonNull(item, "OpportunityItem 不能为空");
            if (!seenProducts.add(item.productId())) {
                throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_ITEM_DUPLICATE_PRODUCT);
            }
        }
        return new OpportunityItems(List.copyOf(rawItems));
    }

    public boolean isEmpty() {
        return items.isEmpty();
    }

    public List<OpportunityItem> asList() {
        return items;
    }

    /** 汇总全部产品明细行的 totalPrice。 */
    public BigDecimal totalAmount() {
        BigDecimal sum = BigDecimal.ZERO.setScale(OpportunityForecast.MONEY_SCALE, RoundingMode.HALF_UP);
        for (OpportunityItem item : items) {
            sum = sum.add(item.totalPrice());
        }
        return sum;
    }
}
