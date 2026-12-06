package com.codecodify.crm.core.modules.inquiry.webhook.adapter.web.response;

import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelView;

import java.time.Instant;

/**
 * 询盘 Webhook 渠道配置列表条目响应 DTO。
 */
public record WebhookChannelResponse(
        String id,
        String name,
        String channelKey,
        String secretPreview,
        String defaultSource,
        String defaultProductCategoryId,
        int rateLimitPerMin,
        boolean enabled,
        String remark,
        Instant createTime,
        Instant updateTime) {

    public static WebhookChannelResponse from(WebhookChannelView view) {
        return new WebhookChannelResponse(
                Long.toString(view.id()),
                view.name(),
                view.channelKey(),
                view.secretPreview(),
                view.defaultSource(),
                view.defaultProductCategoryId() == null ? null : Long.toString(view.defaultProductCategoryId()),
                view.rateLimitPerMin(),
                view.enabled(),
                view.remark(),
                view.createTime(),
                view.updateTime());
    }
}
