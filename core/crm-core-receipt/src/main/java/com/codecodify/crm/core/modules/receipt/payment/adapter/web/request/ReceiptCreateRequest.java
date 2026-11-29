package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptCreateCommand;
import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 新建外贸回款单 HTTP 请求体。
 */
public record ReceiptCreateRequest(
        @Size(max = 64, message = "回款单编号长度不能超过 64 个字符")
        String receiptNo,

        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long customerId,

        @NotNull(message = "关联销售订单 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long orderId,

        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long planId,

        @Size(max = 16, message = "款项类型长度不能超过 16 个字符")
        String paymentType,

        @Size(max = 16, message = "收款方式长度不能超过 16 个字符")
        String paymentMethod,

        @Size(max = 8, message = "收款币种长度不能超过 8 个字符")
        String currency,

        BigDecimal exchangeRate,

        @NotNull(message = "回款金额不能为空")
        BigDecimal amount,

        BigDecimal bankFeeAmount,

        LocalDate receiptDate,

        @Size(max = 128, message = "银行水单号长度不能超过 128 个字符")
        String bankReference,

        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long ownerUserId,

        @Size(max = 1_000, message = "备注长度不能超过 1000 个字符")
        String remark) {

    public ReceiptCreateCommand toCommand() {
        return new ReceiptCreateCommand(
                receiptNo,
                customerId,
                orderId,
                planId,
                paymentType,
                paymentMethod,
                currency,
                exchangeRate,
                amount,
                bankFeeAmount,
                receiptDate,
                bankReference,
                ownerUserId,
                remark);
    }
}
