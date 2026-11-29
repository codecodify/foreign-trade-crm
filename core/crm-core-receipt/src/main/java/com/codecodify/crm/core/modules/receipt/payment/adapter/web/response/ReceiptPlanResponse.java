package com.codecodify.crm.core.modules.receipt.payment.adapter.web.response;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸回款计划 HTTP 响应体（所有雪花 ID 统一转为字符串防前端精度丢失）。
 */
public record ReceiptPlanResponse(
        String id,
        String customerId,
        String customerName,
        String orderId,
        int periodNo,
        String paymentType,
        String currency,
        BigDecimal plannedAmount,
        LocalDate plannedDate,
        int remindDays,
        String receiptId,
        int status,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        String remark,
        Instant createTime) {

    public static ReceiptPlanResponse from(ReceiptPlanView view) {
        return new ReceiptPlanResponse(
                Long.toString(view.id()),
                Long.toString(view.customerId()),
                view.customerName(),
                Long.toString(view.orderId()),
                view.periodNo(),
                view.paymentType(),
                view.currency(),
                view.plannedAmount(),
                view.plannedDate(),
                view.remindDays(),
                view.receiptId() == null ? null : Long.toString(view.receiptId()),
                view.status(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.remark(),
                view.createTime());
    }
}
