package com.codecodify.crm.core.modules.inquiry.webhook.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.inquiry.InquiryErrorCodes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Clock;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Webhook 时间戳重放窗口与 HMAC-SHA256 签名验证器（包内可见）。
 */
@Component
@RequiredArgsConstructor
class WebhookSignatureVerifier {

    private static final long MAX_CLOCK_SKEW_SECONDS = 300L;
    private static final String SHA256_PREFIX = "sha256=";

    private final Clock clock;

    void verify(String signingSecret, String timestampHeader, String signatureHeader, String rawBody) {
        long timestampSeconds = parseAndValidateTimestamp(timestampHeader);
        String candidateHex = normalizeSignatureHex(signatureHeader);
        String signedPayload = timestampSeconds + "." + rawBody;
        String expectedHex = computeHmacSha256Hex(signingSecret, signedPayload);
        if (!MessageDigest.isEqual(
                expectedHex.getBytes(StandardCharsets.UTF_8),
                candidateHex.getBytes(StandardCharsets.UTF_8))) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_SIGNATURE_INVALID);
        }
    }

    private long parseAndValidateTimestamp(String timestampHeader) {
        if (timestampHeader == null || timestampHeader.isBlank()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_TIMESTAMP_EXPIRED);
        }
        long timestampSeconds;
        try {
            timestampSeconds = Long.parseLong(timestampHeader.trim());
        } catch (NumberFormatException _) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_TIMESTAMP_EXPIRED);
        }
        long nowSeconds = clock.instant().getEpochSecond();
        if (Math.abs(nowSeconds - timestampSeconds) > MAX_CLOCK_SKEW_SECONDS) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_TIMESTAMP_EXPIRED);
        }
        return timestampSeconds;
    }

    private static String normalizeSignatureHex(String signatureHeader) {
        if (signatureHeader == null || signatureHeader.isBlank()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_SIGNATURE_INVALID);
        }
        String normalized = signatureHeader.trim().toLowerCase(Locale.ROOT);
        if (normalized.startsWith(SHA256_PREFIX)) {
            normalized = normalized.substring(SHA256_PREFIX.length());
        }
        if (normalized.isEmpty()) {
            throw new BusinessException(InquiryErrorCodes.WEBHOOK_SIGNATURE_INVALID);
        }
        return normalized;
    }

    static String computeHmacSha256Hex(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("初始化 HMAC-SHA256 算法失败", ex);
        }
    }
}
