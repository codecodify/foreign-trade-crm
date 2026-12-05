package com.codecodify.crm.core.modules.receipt.api.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 供看板使用的回款统计 DTO，只包含当前登录用户数据范围内的回款单。
 *
 * @param periodApprovedReceipts 指定时间区间 [startTime, endTime) 内审批通过的回款，按币种汇总
 * @param totalReceived          endTime 之前审批通过的回款（期末累计已回款），按币种汇总
 * @param receiptAmountRanking   期内审批通过的回款按负责人汇总并按折算到主币种的金额降序
 */
public record ReceiptStatisticsDto(
        List<CurrencyAmount> periodApprovedReceipts,
        List<CurrencyAmount> totalReceived,
        List<OwnerAmount> receiptAmountRanking) {

    public ReceiptStatisticsDto {
        periodApprovedReceipts = periodApprovedReceipts == null ? List.of() : List.copyOf(periodApprovedReceipts);
        totalReceived = totalReceived == null ? List.of() : List.copyOf(totalReceived);
        receiptAmountRanking = receiptAmountRanking == null ? List.of() : List.copyOf(receiptAmountRanking);
    }

    /**
     * 同一币种的回款汇总（金额为冲抵订单的回款金额，不扣银行手续费）。
     *
     * @param mainCurrencyAmount 按各回款单到账时锁定的汇率折算到主币种的金额合计
     */
    public record CurrencyAmount(String currency, long count, BigDecimal amount, BigDecimal mainCurrencyAmount) {
    }

    /** 同一负责人的回款汇总（金额已按各回款单到账时锁定的汇率折算到主币种）。 */
    public record OwnerAmount(long ownerUserId, long count, BigDecimal mainCurrencyAmount) {
    }
}
