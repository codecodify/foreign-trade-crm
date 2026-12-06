package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 重置询盘 Webhook 渠道签名密钥 HTTP 请求体。
 */
public record WebhookChannelIdRequest(
        @NotNull(message = "渠道 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id) {
}
