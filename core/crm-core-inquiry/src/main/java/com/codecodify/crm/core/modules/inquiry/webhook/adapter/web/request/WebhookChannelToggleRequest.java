package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 启停询盘 Webhook 渠道 HTTP 请求体。
 */
public record WebhookChannelToggleRequest(
        @NotNull(message = "渠道 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @NotNull(message = "enabled 不能为空")
        Boolean enabled) {
}
