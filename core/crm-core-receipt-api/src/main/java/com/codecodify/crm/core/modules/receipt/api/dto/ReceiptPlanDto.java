package com.codecodify.crm.core.modules.receipt.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 跨模块外贸回款计划只读视图 DTO。
 */
public record ReceiptPlanDto(
        long id,
        long customerId,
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
        Long deptId,
        String remark,
        Instant createTime) {
}
