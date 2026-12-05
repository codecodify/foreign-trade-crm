package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.time.Instant;

/**
 * 基础看板：指定统计区间内的六张卡片，无权查看的卡片 {@code permitted = false}。
 */
public record DashboardView(
        Instant startTime,
        Instant endTime,
        CardView<InquiryOverviewView> inquiry,
        CardView<OpportunityFunnelView> opportunity,
        CardView<OrderPerformanceView> orderPerformance,
        CardView<ReceiptSummaryView> receipt,
        CardView<ReceableView> receivable,
        CardView<CustomerOverviewView> customer) {
}
