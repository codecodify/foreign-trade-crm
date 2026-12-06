package com.codecodify.crm.core.modules.inquiry.webhook.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelView;
import com.codecodify.crm.core.modules.inquiry.webhook.application.port.InquiryWebhookChannelQueryPort;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 询盘 Webhook 渠道仓储与查询端口持久化适配器。
 */
@Repository
@RequiredArgsConstructor
public class InquiryWebhookChannelPersistenceAdapter
        implements InquiryWebhookChannelRepository, InquiryWebhookChannelQueryPort {

    private final InquiryWebhookChannelMapper mapper;

    @Override
    public List<WebhookChannelView> listAll() {
        return mapper.selectAllActive().stream()
                .map(InquiryWebhookChannelPO::toView)
                .toList();
    }

    @Override
    public Optional<WebhookChannelView> getChannel(long id) {
        return Optional.ofNullable(mapper.selectRawById(id)).map(InquiryWebhookChannelPO::toView);
    }

    @Override
    public Optional<InquiryWebhookChannel> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(InquiryWebhookChannelPO::toDomain);
    }

    @Override
    public Optional<InquiryWebhookChannel> findByChannelKey(String channelKey) {
        return Optional.ofNullable(mapper.selectByChannelKey(channelKey)).map(InquiryWebhookChannelPO::toDomain);
    }

    @Override
    public boolean existsByChannelKey(String channelKey) {
        return mapper.countActiveByChannelKey(channelKey) > 0;
    }

    @Override
    public long create(InquiryWebhookChannel channel, long operator, Instant now) {
        var row = InquiryWebhookChannelPO.fromNew(channel, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("写入 Webhook 渠道失败");
        }
        return row.getId();
    }

    @Override
    public boolean update(InquiryWebhookChannel channel, long operator, Instant now) {
        var update = Wrappers.<InquiryWebhookChannelPO>lambdaUpdate()
                .eq(InquiryWebhookChannelPO::getId, channel.persistedId())
                .eq(InquiryWebhookChannelPO::getDeletedMillis, 0L)
                .set(InquiryWebhookChannelPO::getName, channel.name())
                .set(InquiryWebhookChannelPO::getSigningSecret, channel.signingSecret())
                .set(InquiryWebhookChannelPO::getDefaultSource, channel.defaultSource())
                .set(InquiryWebhookChannelPO::getDefaultProductCategoryId, channel.defaultProductCategoryId())
                .set(InquiryWebhookChannelPO::getRateLimitPerMin, channel.rateLimitPerMin())
                .set(InquiryWebhookChannelPO::getEnabled, channel.enabled())
                .set(InquiryWebhookChannelPO::getRemark, channel.remark())
                .set(InquiryWebhookChannelPO::getUpdater, operator)
                .set(InquiryWebhookChannelPO::getUpdateTime, now);
        return mapper.update(null, update) == 1;
    }

    @Override
    public boolean logicalDelete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) == 1;
    }
}
