package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 回款单单主键动作 HTTP 请求体（提交、审批通过、撤回）。
 */
public record ReceiptIdRequest(
        @NotNull(message = "回款单 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long id) {
}
