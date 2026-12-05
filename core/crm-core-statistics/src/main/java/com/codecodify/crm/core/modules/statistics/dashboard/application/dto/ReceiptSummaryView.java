package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 回款汇总卡片。
 *
 * @param mainCurrencyTotalAmount 期内审批通过回款金额折算到主币种的合计
 */
public record ReceiptSummaryView(
        List<CurrencyAmountItemView> periodApprovedReceipts,
        BigDecimal mainCurrencyTotalAmount,
        List<OwnerRankingItemView> receiptAmountRanking) {

    public ReceiptSummaryView {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }
}
