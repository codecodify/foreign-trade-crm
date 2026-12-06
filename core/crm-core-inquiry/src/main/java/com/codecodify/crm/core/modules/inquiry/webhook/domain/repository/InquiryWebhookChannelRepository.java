package com.codecodify.crm.core.modules.inquiry.webhook.domain.repository;

import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;

import java.time.Instant;
import java.util.Optional;

/**
 * 询盘 Webhook 渠道配置领域仓储接口。
 */
public interface InquiryWebhookChannelRepository {

    Optional<InquiryWebhookChannel> lockById(long id);

    Optional<InquiryWebhookChannel> findByChannelKey(String channelKey);

    boolean existsByChannelKey(String channelKey);

    long create(InquiryWebhookChannel channel, long operator, Instant now);

    boolean update(InquiryWebhookChannel channel, long operator, Instant now);

    boolean logicalDelete(long id, long operator, Instant now);
}
