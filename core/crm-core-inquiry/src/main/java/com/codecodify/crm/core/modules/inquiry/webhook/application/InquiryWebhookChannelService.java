package com.codecodify.crm.core.modules.inquiry.webhook.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import com.codecodify.crm.core.modules.inquiry.support.transaction.InquiryWriteTransactions;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelCreateCommand;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelUpdateCommand;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookChannelView;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookSecretView;
import com.codecodify.crm.core.modules.inquiry.webhook.application.port.InquiryWebhookChannelQueryPort;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import com.codecodify.crm.core.modules.product.api.ProductApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;

/**
 * 询盘公共 Webhook 渠道管理服务：提供渠道配置列表、新建（生成一次性签名密钥）、更新、启停、密钥轮换与逻辑删除。
 */
@Service
@RequiredArgsConstructor
public class InquiryWebhookChannelService {

    public static final String PUBLIC_WEBHOOK_PATH = "/public-api/inquiry/webhook";
    private static final int SECRET_BYTE_LENGTH = 32;

    private final InquiryWebhookChannelRepository channelRepository;
    private final InquiryWebhookChannelQueryPort channelQueries;
    private final ProductApi productApi;
    private final InquiryAuditOperatorResolver operatorResolver;
    private final InquiryWriteTransactions writeTransactions;
    private final Clock clock;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional(readOnly = true)
    public List<WebhookChannelView> listChannels() {
        return channelQueries.listAll();
    }

    public WebhookSecretView createChannel(WebhookChannelCreateCommand command) {
        Objects.requireNonNull(command, "WebhookChannelCreateCommand 不能为空");
        validateDefaultCategoryIfPresent(command.defaultProductCategoryId());
        String rawSecret = generateSecret();
        InquiryWebhookChannel channel = InquiryWebhookChannel.create(
                command.name(),
                command.channelKey(),
                rawSecret,
                command.defaultSource(),
                command.defaultProductCategoryId(),
                command.rateLimitPerMin(),
                command.remark());

        return writeTransactions.required(() -> {
            if (channelRepository.existsByChannelKey(channel.channelKey())) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_KEY_EXISTS);
            }
            long id = channelRepository.create(channel, operatorResolver.resolve(), clock.instant());
            return new WebhookSecretView(id, channel.channelKey(), rawSecret, PUBLIC_WEBHOOK_PATH);
        });
    }

    public void updateChannel(WebhookChannelUpdateCommand command) {
        Objects.requireNonNull(command, "WebhookChannelUpdateCommand 不能为空");
        if (command.id() <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        validateDefaultCategoryIfPresent(command.defaultProductCategoryId());
        writeTransactions.required(() -> {
            InquiryWebhookChannel channel = channelRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND));
            channel.update(
                    command.name(),
                    command.defaultSource(),
                    command.defaultProductCategoryId(),
                    command.rateLimitPerMin(),
                    command.remark());
            if (!channelRepository.update(channel, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND);
            }
        });
    }

    public void toggleChannel(long id, boolean enabled) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            InquiryWebhookChannel channel = channelRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND));
            channel.setEnabled(enabled);
            if (!channelRepository.update(channel, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND);
            }
        });
    }

    public WebhookSecretView rotateSecret(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        String newSecret = generateSecret();
        return writeTransactions.required(() -> {
            InquiryWebhookChannel channel = channelRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND));
            channel.rotateSecret(newSecret);
            if (!channelRepository.update(channel, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND);
            }
            return new WebhookSecretView(channel.persistedId(), channel.channelKey(), newSecret, PUBLIC_WEBHOOK_PATH);
        });
    }

    public void deleteChannel(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            channelRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND));
            if (!channelRepository.logicalDelete(id, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND);
            }
        });
    }

    private void validateDefaultCategoryIfPresent(Long categoryId) {
        if (categoryId == null) {
            return;
        }
        if (categoryId <= 0L) {
            throw new InvalidParameterException("defaultProductCategoryId 必须大于 0");
        }
        if (productApi.getCategory(categoryId).isEmpty()) {
            throw new InvalidParameterException("默认产品分类不存在：" + categoryId);
        }
    }

    private String generateSecret() {
        byte[] bytes = new byte[SECRET_BYTE_LENGTH];
        secureRandom.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }
}
