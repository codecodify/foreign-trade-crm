package com.codecodify.crm.core.modules.inquiry.webhook.application.dto;

/**
 * 更新询盘 Webhook 渠道命令 DTO。
 */
public record WebhookChannelUpdateCommand(
        long id,
        String name,
        String defaultSource,
        Long defaultProductCategoryId,
        Integer rateLimitPerMin,
        String remark) {
}
