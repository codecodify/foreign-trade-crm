package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response;

import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookSecretView;

/**
 * Webhook 渠道创建或重置密钥后的一次性明文密钥响应 DTO。
 */
public record WebhookChannelSecretResponse(
        String id,
        String channelKey,
        String signingSecret,
        String webhookPath) {

    public static WebhookChannelSecretResponse from(WebhookSecretView view) {
        return new WebhookChannelSecretResponse(
                Long.toString(view.id()),
                view.channelKey(),
                view.signingSecret(),
                view.webhookPath());
    }
}
