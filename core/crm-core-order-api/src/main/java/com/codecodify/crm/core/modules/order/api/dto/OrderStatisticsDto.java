package com.codecodify.crm.core.modules.order.api.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 供看板使用的销售订单统计 DTO，只包含当前登录用户数据范围内的订单。
 *
 * @param periodApprovedOrders      指定时间区间 [startTime, endTime) 内审批通过且未取消的订单，按币种汇总
 * @param outstandingApprovedOrders endTime 之前审批通过且未取消的订单（期末未结订单），按币种汇总
 * @param orderAmountRanking        期内审批通过且未取消的订单，按业绩归属人汇总并按折算到主币种的金额降序
 * @param performanceDeptAmounts    同一批订单按业绩归属部门汇总并按折算到主币种的金额降序
 */
public record OrderStatisticsDto(
        List<CurrencyAmount> periodApprovedOrders,
        List<CurrencyAmount> outstandingApprovedOrders,
        List<OwnerAmount> orderAmountRanking,
        List<DeptAmount> performanceDeptAmounts) {

    public OrderStatisticsDto {
        periodApprovedOrders = periodApprovedOrders == null ? List.of() : List.copyOf(periodApprovedOrders);
        outstandingApprovedOrders = outstandingApprovedOrders == null ? List.of() : List.copyOf(outstandingApprovedOrders);
        orderAmountRanking = orderAmountRanking == null ? List.of() : List.copyOf(orderAmountRanking);
        performanceDeptAmounts = performanceDeptAmounts == null ? List.of() : List.copyOf(performanceDeptAmounts);
    }

    /**
     * 同一币种的订单汇总。
     *
     * @param mainCurrencyAmount 按各订单建单时锁定的汇率折算到主币种的金额合计
     */
    public record CurrencyAmount(String currency, long count, BigDecimal amount, BigDecimal mainCurrencyAmount) {
    }

    /** 同一业绩归属人的订单汇总（金额已按各订单建单时锁定的汇率折算到主币种）。 */
    public record OwnerAmount(long ownerUserId, long count, BigDecimal mainCurrencyAmount) {
    }

    /** 同一业绩归属部门的订单汇总（金额已折算到主币种）；deptId 为空表示未设置业绩归属部门。 */
    public record DeptAmount(Long deptId, long count, BigDecimal mainCurrencyAmount) {
    }
}
