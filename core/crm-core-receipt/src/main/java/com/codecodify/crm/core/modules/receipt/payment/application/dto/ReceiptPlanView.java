package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸回款计划只读视图。
 */
public record ReceiptPlanView(
        long id,
        long customerId,
        String customerName,
        long orderId,
        int periodNo,
        String paymentType,
        String currency,
        BigDecimal plannedAmount,
        LocalDate plannedDate,
        int remindDays,
        Long receiptId,
        int status,
        long ownerUserId,
        String ownerUserName,
        Long deptId,
        String remark,
        Instant createTime) {

    public ReceiptPlanView withEnrichment(String customerDisplayName, String ownerDisplayName) {
        return new ReceiptPlanView(
                id,
                customerId,
                customerDisplayName,
                orderId,
                periodNo,
                paymentType,
                currency,
                plannedAmount,
                plannedDate,
                remindDays,
                receiptId,
                status,
                ownerUserId,
                ownerDisplayName,
                deptId,
                remark,
                createTime);
    }
}
