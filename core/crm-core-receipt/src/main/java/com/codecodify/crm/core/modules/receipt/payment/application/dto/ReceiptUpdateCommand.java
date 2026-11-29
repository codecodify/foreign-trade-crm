package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 修改草稿或已驳回状态回款单命令。
 */
public record ReceiptUpdateCommand(
        long id,
        Long planId,
        String paymentType,
        String paymentMethod,
        String currency,
        BigDecimal exchangeRate,
        BigDecimal amount,
        BigDecimal bankFeeAmount,
        LocalDate receiptDate,
        String bankReference,
        String remark) {

    public ReceiptUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("回款单 id 必须大于 0");
        }
        if (planId != null && planId <= 0L) {
            throw new InvalidParameterException("planId 必须大于 0");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("amount 必须大于 0");
        }
    }
}
