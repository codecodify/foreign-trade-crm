package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OrderPerformanceView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 订单业绩卡片。
 *
 * @param mainCurrencyTotalAmount 期内审批通过订单金额折算到主币种的合计
 * @param deptAmountRanking       同一批订单按业绩归属部门汇总，按折算到主币种的金额降序
 */
public record OrderPerformanceResponse(
        List<CurrencyAmountResponse> periodApprovedOrders,
        BigDecimal mainCurrencyTotalAmount,
        List<RankingItemResponse> orderAmountRanking,
        List<DeptRankingItemResponse> deptAmountRanking) {

    public OrderPerformanceResponse {
        periodApprovedOrders = periodApprovedOrders == null ? List.of() : List.copyOf(periodApprovedOrders);
        orderAmountRanking = orderAmountRanking == null ? List.of() : List.copyOf(orderAmountRanking);
        deptAmountRanking = deptAmountRanking == null ? List.of() : List.copyOf(deptAmountRanking);
    }

    public static OrderPerformanceResponse from(OrderPerformanceView view) {
        return new OrderPerformanceResponse(
                view.periodApprovedOrders().stream().map(CurrencyAmountResponse::from).toList(),
                view.mainCurrencyTotalAmount(),
                view.orderAmountRanking().stream().map(RankingItemResponse::from).toList(),
                view.deptAmountRanking().stream().map(DeptRankingItemResponse::from).toList());
    }
}
