package com.codecodify.crm.core.modules.receipt.payment.adapter.web.response;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 外贸销售回款单 HTTP 响应体（所有雪花 ID 统一转为字符串防前端精度丢失）。
 */
public record ReceiptResponse(
        String id,
        String receiptNo,
        String customerId,
        String customerName,
        String orderId,
        String planId,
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
        String approverUserId,
        Instant approveTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        String remark,
        Instant createTime) {

    public static ReceiptResponse from(ReceiptView view) {
        return new ReceiptResponse(
                Long.toString(view.id()),
                view.receiptNo(),
                Long.toString(view.customerId()),
                view.customerName(),
                Long.toString(view.orderId()),
                view.planId() == null ? null : Long.toString(view.planId()),
                view.paymentType(),
                view.paymentMethod(),
                view.currency(),
                view.exchangeRate(),
                view.amount(),
                view.bankFeeAmount(),
                view.netReceivedAmount(),
                view.receiptDate(),
                view.bankReference(),
                view.status(),
                view.rejectReason(),
                view.approverUserId() == null ? null : Long.toString(view.approverUserId()),
                view.approveTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.remark(),
                view.createTime());
    }
}
