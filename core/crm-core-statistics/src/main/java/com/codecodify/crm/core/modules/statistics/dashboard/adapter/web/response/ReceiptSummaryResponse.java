package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.ReceiptSummaryView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 回款汇总卡片。
 *
 * @param mainCurrencyTotalAmount 期内审批通过回款金额折算到主币种的合计
 */
public record ReceiptSummaryResponse(
        List<CurrencyAmountResponse> periodApprovedReceipts,
        BigDecimal mainCurrencyTotalAmount,
        List<RankingItemResponse> receiptAmountRanking) {

    public ReceiptSummaryResponse {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }

    public static ReceiptSummaryResponse from(ReceiptSummaryView view) {
        return new ReceiptSummaryResponse(
                view.periodApprovedReceipts().stream().map(CurrencyAmountResponse::from).toList(),
                view.mainCurrencyTotalAmount(),
                view.receiptAmountRanking().stream().map(RankingItemResponse::from).toList());
    }
}
