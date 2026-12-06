package com.codecodify.crm.core.modules.inquiry.webhook.application.dto;

import java.time.Instant;

/**
 * 询盘 Webhook 渠道配置只读视图（仅返回签名密钥脱敏预览）。
 */
public record WebhookChannelView(
        long id,
        String name,
        String channelKey,
        String secretPreview,
        String defaultSource,
        Long defaultProductCategoryId,
        int rateLimitPerMin,
        boolean enabled,
        String remark,
        Instant createTime,
        Instant updateTime) {
}
