package com.codecodify.crm.core.modules.receipt.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 跨模块外贸回款单只读视图 DTO。
 */
public record ReceiptDto(
        long id,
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
        BigDecimal netReceivedAmount,
        LocalDate receiptDate,
        String bankReference,
        int status,
        String rejectReason,
        Long approverUserId,
        Instant approveTime,
        long ownerUserId,
        Long deptId,
        String remark,
        Instant createTime) {
}
