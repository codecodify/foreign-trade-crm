package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.List;

/**
 * 订单业绩卡片。
 */
public record OrderPerformanceView(
        List<CurrencyAmountItemView> periodApprovedOrders,
        List<OwnerRankingItemView> orderAmountRanking) {

    public OrderPerformanceView {
        periodApprovedOrders = periodApprovedOrders == null ? List.of() : List.copyOf(periodApprovedOrders);
        orderAmountRanking = orderAmountRanking == null ? List.of() : List.copyOf(orderAmountRanking);
    }
}
