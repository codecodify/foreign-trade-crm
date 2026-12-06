package com.codecodify.crm.core.modules.inquiry.webhook.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryApplicationService;
import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryCreateCommand;
import com.codecodify.crm.core.modules.inquiry.webhook.application.dto.WebhookIngestResultView;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.model.InquiryWebhookChannel;
import com.codecodify.crm.core.modules.inquiry.webhook.domain.repository.InquiryWebhookChannelRepository;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * 询盘公共 Webhook 匿名接入应用服务：
 * 依次完成渠道可用性校验、时间戳防重放与 HMAC-SHA256 签名验签、IP 限流与载荷解析，
 * 再以受限系统执行作用域复用到访询盘分级与自动分配流程。
 */
@Service
@RequiredArgsConstructor
public class InquiryWebhookIngestService {

    private static final int MAX_PAYLOAD_BYTES = 65_536;
    private static final Set<String> BYPASS_BIZ_TYPES = Set.of("inquiry", "customer", "product");
    private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

    private final InquiryWebhookChannelRepository channelRepository;
    private final WebhookSignatureVerifier signatureVerifier;
    private final WebhookRateLimiter rateLimiter;
    private final InquiryApplicationService inquiryApplicationService;
    private final DataPermissionApi dataPermissionApi;

    public WebhookIngestResultView ingest(
            String channelKey,
            String timestampHeader,
            String signatureHeader,
            String rawBody,
            String clientIp) {
        if (channelKey == null || channelKey.isBlank()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND);
        }
        String normalizedKey = channelKey.trim();
        InquiryWebhookChannel channel = channelRepository.findByChannelKey(normalizedKey)
                .orElseThrow(() -> new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_NOT_FOUND));
        if (!channel.enabled()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_CHANNEL_DISABLED);
        }

        if (rawBody == null || rawBody.isBlank()
                || rawBody.getBytes(StandardCharsets.UTF_8).length > MAX_PAYLOAD_BYTES) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }

        signatureVerifier.verify(channel.signingSecret(), timestampHeader, signatureHeader, rawBody);
        rateLimiter.acquireOrThrow(channel.channelKey(), clientIp, channel.rateLimitPerMin());

        InquiryCreateCommand command = parsePayloadToCommand(rawBody, channel);
        long inquiryId = dataPermissionApi.callWithSystemBypass(
                BYPASS_BIZ_TYPES,
                () -> inquiryApplicationService.createInquiry(command));
        return new WebhookIngestResultView(inquiryId, channel.channelKey());
    }

    private static InquiryCreateCommand parsePayloadToCommand(String rawBody, InquiryWebhookChannel channel) {
        JsonNode root;
        try {
            root = JSON_MAPPER.readTree(rawBody);
        } catch (JacksonException _) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        if (root == null || !root.isObject()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }

        String subject = readOptionalText(root, "subject");
        String content = readOptionalText(root, "content");
        if (subject == null || content == null) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }

        Long productId = readOptionalPositiveLong(root, "productId");
        Long productCategoryId = readOptionalPositiveLong(root, "productCategoryId");
        if (productCategoryId == null) {
            productCategoryId = channel.defaultProductCategoryId();
        }
        Integer expectedQuantity = readOptionalPositiveInt(root, "expectedQuantity");

        return new InquiryCreateCommand(
                channel.defaultSource(),
                subject,
                content,
                readOptionalText(root, "companyName"),
                readOptionalText(root, "contactName"),
                readOptionalText(root, "email"),
                readOptionalText(root, "mobile"),
                readOptionalText(root, "whatsapp"),
                readOptionalText(root, "website"),
                readOptionalText(root, "countryCode"),
                productId,
                productCategoryId,
                expectedQuantity,
                null);
    }

    private static String readOptionalText(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        if (!node.isString()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        String text = node.asString();
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private static Long readOptionalPositiveLong(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        long value;
        if (node.isIntegralNumber()) {
            value = node.longValue();
        } else if (node.isString()) {
            String text = node.asString();
            if (text == null || text.isBlank()) {
                return null;
            }
            try {
                value = Long.parseLong(text.trim());
            } catch (NumberFormatException _) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
            }
        } else {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        if (value <= 0L) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        return value;
    }

    private static Integer readOptionalPositiveInt(JsonNode root, String field) {
        JsonNode node = root.get(field);
        if (node == null || node.isNull()) {
            return null;
        }
        int value;
        if (node.isIntegralNumber()) {
            long raw = node.longValue();
            if (raw < 1L || raw > Integer.MAX_VALUE) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
            }
            value = (int) raw;
        } else if (node.isString()) {
            String text = node.asString();
            if (text == null || text.isBlank()) {
                return null;
            }
            try {
                value = Integer.parseInt(text.trim());
            } catch (NumberFormatException _) {
                throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
            }
        } else {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        if (value < 1) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_PAYLOAD_INVALID);
        }
        return value;
    }
}
