package com.codecodify.crm.core.modules.inquiry.webhook.application.dto;

/**
 * Webhook 渠道创建或重置密钥后的一次性明文密钥视图。
 */
public record WebhookSecretView(
        long id,
        String channelKey,
        String signingSecret,
        String webhookPath) {
}
