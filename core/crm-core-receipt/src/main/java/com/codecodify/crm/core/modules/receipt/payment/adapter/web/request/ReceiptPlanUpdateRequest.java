package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanUpdateCommand;
import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIdDeserializer;
import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 修改外贸回款计划 HTTP 请求体。
 */
public record ReceiptPlanUpdateRequest(
        @NotNull(message = "回款计划 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long id,

        @NotNull(message = "回款期数不能为空")
        @JsonDeserialize(using = StrictReceiptIntegerDeserializer.class)
        Integer periodNo,

        @Size(max = 16, message = "款项类型长度不能超过 16 个字符")
        String paymentType,

        @NotNull(message = "计划回款金额不能为空")
        BigDecimal plannedAmount,

        @NotNull(message = "计划回款日期不能为空")
        LocalDate plannedDate,

        @JsonDeserialize(using = StrictReceiptIntegerDeserializer.class)
        Integer remindDays,

        @Size(max = 500, message = "备注长度不能超过 500 个字符")
        String remark) {

    public ReceiptPlanUpdateCommand toCommand() {
        return new ReceiptPlanUpdateCommand(
                id,
                periodNo,
                paymentType,
                plannedAmount,
                plannedDate,
                remindDays,
                remark);
    }
}
