package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新建外贸回款单命令。
 */
public record ReceiptCreateCommand(
        String receiptNo,
        long customerId,
        long orderId,
        Long planId,
        String paymentType,
        String paymentMethod,
        String currency,
        BigDecimal exchangeRate,
        BigDecimal amount,
        BigDecimal bankFeeAmount,
        LocalDate receiptDate,
        String bankReference,
        Long ownerUserId,
        String remark) {

    public ReceiptCreateCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (orderId <= 0L) {
            throw new InvalidParameterException("orderId 必须大于 0");
        }
        if (planId != null && planId <= 0L) {
            throw new InvalidParameterException("planId 必须大于 0");
        }
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("amount 必须大于 0");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
