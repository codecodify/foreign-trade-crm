package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIntegerDeserializer;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelUpdateCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 更新询盘 Webhook 渠道 HTTP 请求体。
 */
public record WebhookChannelUpdateRequest(
        @NotNull(message = "渠道 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @NotBlank(message = "渠道名称不能为空")
        @Size(max = 100, message = "渠道名称长度不能超过 100 个字符")
        String name,

        @Size(max = 32, message = "默认来源长度不能超过 32 个字符")
        String defaultSource,

        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long defaultProductCategoryId,

        @JsonDeserialize(using = StrictInquiryIntegerDeserializer.class)
        Integer rateLimitPerMin,

        @Size(max = 255, message = "备注长度不能超过 255 个字符")
        String remark) {

    public WebhookChannelUpdateCommand toCommand() {
        return new WebhookChannelUpdateCommand(
                id,
                name,
                defaultSource,
                defaultProductCategoryId,
                rateLimitPerMin,
                remark);
    }
}
