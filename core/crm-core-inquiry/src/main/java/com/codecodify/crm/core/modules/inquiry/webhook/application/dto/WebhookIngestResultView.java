package com.codecodify.crm.core.modules.inquiry.webhook.application.dto;

/**
 * 公共 Webhook 接收询盘结果视图。
 */
public record WebhookIngestResultView(
        long inquiryId,
        String channelKey) {
}
