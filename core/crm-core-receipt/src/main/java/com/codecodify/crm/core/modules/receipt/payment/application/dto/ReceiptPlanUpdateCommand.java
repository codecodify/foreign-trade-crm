package com.codecodify.crm.core.modules.receipt.payment.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 修改未绑定回款计划命令。
 */
public record ReceiptPlanUpdateCommand(
        long id,
        int periodNo,
        String paymentType,
        BigDecimal plannedAmount,
        LocalDate plannedDate,
        Integer remindDays,
        String remark) {

    public ReceiptPlanUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("回款计划 id 必须大于 0");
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
    }
}
