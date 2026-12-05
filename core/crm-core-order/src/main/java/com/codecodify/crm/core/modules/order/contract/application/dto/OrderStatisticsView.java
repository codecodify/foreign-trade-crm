package com.codecodify.crm.core.modules.order.contract.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 看板销售订单统计只读视图，只含当前用户数据范围内的订单。
 */
public record OrderStatisticsView(
        List<CurrencyAmount> periodApprovedOrders,
        List<CurrencyAmount> outstandingApprovedOrders,
        List<OwnerAmount> orderAmountRanking) {

    public OrderStatisticsView {
        periodApprovedOrders = periodApprovedOrders == null ? List.of() : List.copyOf(periodApprovedOrders);
        outstandingApprovedOrders = outstandingApprovedOrders == null ? List.of() : List.copyOf(outstandingApprovedOrders);
        orderAmountRanking = orderAmountRanking == null ? List.of() : List.copyOf(orderAmountRanking);
    }

    /** 同一币种的订单汇总。 */
    public record CurrencyAmount(String currency, long count, BigDecimal amount) {
    }

    /** 同一业绩归属人的订单汇总（金额已按建单时锁定的汇率折算到主币种）。 */
    public record OwnerAmount(long ownerUserId, long count, BigDecimal mainCurrencyAmount) {
    }
}
