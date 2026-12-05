package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.time.Instant;

/**
 * 基础看板：指定统计区间内的八张卡片，无权查看的卡片 {@code permitted = false}。
 *
 * @param mainCurrency 主币种（ISO 4217 代码）；企业尚未设置主币种时为空，此时各处折算金额仍按单据汇率给出，但没有统一的币种标签
 */
public record DashboardView(
        Instant startTime,
        Instant endTime,
        String mainCurrency,
        CardView<InquiryOverviewView> inquiry,
        CardView<OpportunityFunnelView> opportunity,
        CardView<OrderPerformanceView> orderPerformance,
        CardView<ReceiptSummaryView> receipt,
        CardView<ReceivableView> receivable,
        CardView<CustomerOverviewView> customer,
        CardView<PoolTurnoverView> poolTurnover,
        CardView<FollowUpCompletionView> followUpCompletion) {
}
