package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response;

import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookIngestResultView;

/**
 * 公共 Webhook 接入询盘成功响应 DTO。
 */
public record WebhookIngestResponse(
        String inquiryId,
        String channelKey) {

    public static WebhookIngestResponse from(WebhookIngestResultView view) {
        return new WebhookIngestResponse(Long.toString(view.inquiryId()), view.channelKey());
    }
}
