package com.codecodify.crm.core.modules.inquiry.webhook.application.dto;

/**
 * 新建询盘 Webhook 渠道命令 DTO。
 */
public record WebhookChannelCreateCommand(
        String name,
        String channelKey,
        String defaultSource,
        Long defaultProductCategoryId,
        Integer rateLimitPerMin,
        String remark) {
}
