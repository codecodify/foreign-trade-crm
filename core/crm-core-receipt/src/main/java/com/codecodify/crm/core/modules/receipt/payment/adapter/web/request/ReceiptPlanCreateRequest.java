package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanCreateCommand;
import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIdDeserializer;
import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新建外贸回款计划 HTTP 请求体。
 */
public record ReceiptPlanCreateRequest(
        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long customerId,

        @NotNull(message = "关联销售订单 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long orderId,

        @NotNull(message = "回款期数不能为空")
        @JsonDeserialize(using = StrictReceiptIntegerDeserializer.class)
        Integer periodNo,

        @Size(max = 16, message = "款项类型长度不能超过 16 个字符")
        String paymentType,

        @Size(max = 8, message = "币种长度不能超过 8 个字符")
        String currency,

        @NotNull(message = "计划回款金额不能为空")
        BigDecimal plannedAmount,

        @NotNull(message = "计划回款日期不能为空")
        LocalDate plannedDate,

        @JsonDeserialize(using = StrictReceiptIntegerDeserializer.class)
        Integer remindDays,

        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long ownerUserId,

        @Size(max = 500, message = "备注长度不能超过 500 个字符")
        String remark) {

    public ReceiptPlanCreateCommand toCommand() {
        return new ReceiptPlanCreateCommand(
                customerId,
                orderId,
                periodNo,
                paymentType,
                currency,
                plannedAmount,
                plannedDate,
                remindDays,
                ownerUserId,
                remark);
    }
}
