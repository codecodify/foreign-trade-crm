package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OrderPerformanceView;

import java.util.List;

/**
 * 订单业绩卡片。
 */
public record OrderPerformanceResponse(
        List<CurrencyAmountResponse> periodApprovedOrders,
        List<RankingItemResponse> orderAmountRanking) {

    public OrderPerformanceResponse {
        periodApprovedOrders = periodApprovedOrders == null ? List.of() : List.copyOf(periodApprovedOrders);
        orderAmountRanking = orderAmountRanking == null ? List.of() : List.copyOf(orderAmountRanking);
    }

    public static OrderPerformanceResponse from(OrderPerformanceView view) {
        return new OrderPerformanceResponse(
                view.periodApprovedOrders().stream().map(CurrencyAmountResponse::from).toList(),
                view.orderAmountRanking().stream().map(RankingItemResponse::from).toList());
    }
}
