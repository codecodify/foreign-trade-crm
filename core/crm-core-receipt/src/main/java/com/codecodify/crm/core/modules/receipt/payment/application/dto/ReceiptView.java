package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸回款单只读视图。
 */
public record ReceiptView(
        long id,
        String receiptNo,
        long customerId,
        String customerName,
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
        String ownerUserName,
        Long deptId,
        String remark,
        Instant createTime) {

    public ReceiptView withEnrichment(String customerDisplayName, String ownerDisplayName) {
        return new ReceiptView(
                id,
                receiptNo,
                customerId,
                customerDisplayName,
                orderId,
                planId,
                paymentType,
                paymentMethod,
                currency,
                exchangeRate,
                amount,
                bankFeeAmount,
                netReceivedAmount,
                receiptDate,
                bankReference,
                status,
                rejectReason,
                approverUserId,
                approveTime,
                ownerUserId,
                ownerDisplayName,
                deptId,
                remark,
                createTime);
    }
}
