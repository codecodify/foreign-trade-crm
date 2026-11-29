package com.codecodify.crm.core.modules.receipt.payment.adapter.web.request;

import com.codecodify.crm.core.modules.receipt.support.web.binding.StrictReceiptIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 审批驳回回款单 HTTP 请求体。
 */
public record ReceiptRejectRequest(
        @NotNull(message = "回款单 ID 不能为空")
        @JsonDeserialize(using = StrictReceiptIdDeserializer.class)
        Long id,

        @Size(max = 255, message = "驳回原因长度不能超过 255 个字符")
        String rejectReason) {
}
