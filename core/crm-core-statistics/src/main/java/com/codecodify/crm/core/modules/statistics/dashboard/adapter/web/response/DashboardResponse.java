package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CardView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.DashboardView;

import java.time.Instant;
import java.util.function.Function;

/**
 * 基础看板 HTTP 响应体：统计区间、主币种与八张卡片，无权查看的卡片 {@code permitted = false} 且 {@code data} 为空。
 *
 * @param mainCurrency 主币种（ISO 4217 代码）；企业尚未设置主币种时为空
 */
public record DashboardResponse(
        Instant startTime,
        Instant endTime,
        String mainCurrency,
        Card<InquiryOverviewResponse> inquiry,
        Card<OpportunityFunnelResponse> opportunity,
        Card<OrderPerformanceResponse> orderPerformance,
        Card<ReceiptSummaryResponse> receipt,
        Card<ReceivableResponse> receivable,
        Card<CustomerOverviewResponse> customer,
        Card<PoolTurnoverResponse> poolTurnover,
        Card<FollowUpCompletionResponse> followUpCompletion) {

    public static DashboardResponse from(DashboardView view) {
        return new DashboardResponse(
                view.startTime(),
                view.endTime(),
                view.mainCurrency(),
                toCard(view.inquiry(), InquiryOverviewResponse::from),
                toCard(view.opportunity(), OpportunityFunnelResponse::from),
                toCard(view.orderPerformance(), OrderPerformanceResponse::from),
                toCard(view.receipt(), ReceiptSummaryResponse::from),
                toCard(view.receivable(), ReceivableResponse::from),
                toCard(view.customer(), CustomerOverviewResponse::from),
                toCard(view.poolTurnover(), PoolTurnoverResponse::from),
                toCard(view.followUpCompletion(), FollowUpCompletionResponse::from));
    }

    private static <T, R> Card<R> toCard(CardView<T> card, Function<T, R> mapper) {
        return new Card<>(card.permitted(), card.permitted() ? mapper.apply(card.data()) : null);
    }

    /** 看板卡片：有查看权限时携带数据，无权查看时只有 {@code permitted = false}。 */
    public record Card<T>(boolean permitted, T data) {
    }
}
