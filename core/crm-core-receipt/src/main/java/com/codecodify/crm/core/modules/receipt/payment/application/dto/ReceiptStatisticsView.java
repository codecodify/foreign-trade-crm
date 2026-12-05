package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 看板回款统计只读视图，只含当前用户数据范围内的回款单。
 */
public record ReceiptStatisticsView(
        List<CurrencyAmount> periodApprovedReceipts,
        List<CurrencyAmount> totalReceived,
        List<OwnerAmount> receiptAmountRanking) {

    public ReceiptStatisticsView {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        totalReceived = totalReceived == null ? List.of() : List.copyOf(totalReceived);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }

    /** 同一币种的回款汇总（金额为冲抵订单的回款金额；mainCurrencyAmount 为按到账汇率折算到主币种的金额）。 */
    public record CurrencyAmount(String currency, long count, BigDecimal amount, BigDecimal mainCurrencyAmount) {
    }

    /** 同一负责人的回款汇总（金额已按到账时锁定的汇率折算到主币种）。 */
    public record OwnerAmount(long ownerUserId, long count, BigDecimal mainCurrencyAmount) {
    }
}
