package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.util.List;

/**
 * 回款汇总卡片。
 */
public record ReceiptSummaryView(
        List<CurrencyAmountItemView> periodApprovedReceipts,
        List<OwnerRankingItemView> receiptAmountRanking) {

    public ReceiptSummaryView {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }
}
