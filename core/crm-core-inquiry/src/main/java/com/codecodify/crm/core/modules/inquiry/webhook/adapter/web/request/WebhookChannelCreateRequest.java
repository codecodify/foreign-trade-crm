package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIntegerDeserializer;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelCreateCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 新建询盘 Webhook 渠道 HTTP 请求体。
 */
public record WebhookChannelCreateRequest(
        @NotBlank(message = "渠道名称不能为空")
        @Size(max = 100, message = "渠道名称长度不能超过 100 个字符")
        String name,

        @NotBlank(message = "渠道标识 channelKey 不能为空")
        @Size(min = 2, max = 64, message = "渠道标识长度须为 2 至 64 个字符")
        String channelKey,

        @Size(max = 32, message = "默认来源长度不能超过 32 个字符")
        String defaultSource,

        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long defaultProductCategoryId,

        @JsonDeserialize(using = StrictInquiryIntegerDeserializer.class)
        Integer rateLimitPerMin,

        @Size(max = 255, message = "备注长度不能超过 255 个字符")
        String remark) {

    public WebhookChannelCreateCommand toCommand() {
        return new WebhookChannelCreateCommand(
                name,
                channelKey,
                defaultSource,
                defaultProductCategoryId,
                rateLimitPerMin,
                remark);
    }
}
