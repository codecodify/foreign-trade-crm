package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceiptSummaryView;

import java.util.List;

/**
 * 回款汇总卡片。
 */
public record ReceiptSummaryResponse(
        List<CurrencyAmountResponse> periodApprovedReceipts,
        List<RankingItemResponse> receiptAmountRanking) {

    public ReceiptSummaryResponse {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }

    public static ReceiptSummaryResponse from(ReceiptSummaryView view) {
        return new ReceiptSummaryResponse(
                view.periodApprovedReceipts().stream().map(CurrencyAmountResponse::from).toList(),
                view.receiptAmountRanking().stream().map(RankingItemResponse::from).toList());
    }
}
