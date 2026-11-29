package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新建外贸回款计划命令。
 */
public record ReceiptPlanCreateCommand(
        long customerId,
        long orderId,
        int periodNo,
        String paymentType,
        String currency,
        BigDecimal plannedAmount,
        LocalDate plannedDate,
        Integer remindDays,
        Long ownerUserId,
        String remark) {

    public ReceiptPlanCreateCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (orderId <= 0L) {
            throw new InvalidParameterException("orderId 必须大于 0");
        }
        if (periodNo <= 0) {
            throw new InvalidParameterException("periodNo 必须大于等于 1");
        }
        if (plannedAmount == null || plannedAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("plannedAmount 必须大于 0");
        }
        if (plannedDate == null) {
            throw new InvalidParameterException("plannedDate 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
