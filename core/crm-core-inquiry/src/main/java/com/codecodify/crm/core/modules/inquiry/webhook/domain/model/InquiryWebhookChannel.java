package com.codecodify.crm.core.modules.inquiry.webhook.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 询盘 Webhook 接收渠道领域实体：封装独立站表单或外部平台回调的签名校验、默认来源、默认产品线及限流规则。
 */
public final class InquiryWebhookChannel {

    private static final int MAX_NAME_LEN = 100;
    private static final int MAX_SECRET_LEN = 128;
    private static final int MAX_REMARK_LEN = 255;
    private static final int MIN_RATE_LIMIT = 1;
    private static final int MAX_RATE_LIMIT = 1000;
    private static final int DEFAULT_RATE_LIMIT = 60;
    private static final Pattern CHANNEL_KEY_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{2,64}$");
    private static final Set<String> ALLOWED_SOURCES = Set.of("WEBSITE_FORM", "PLATFORM", "EMAIL");

    private final Long id;
    private String name;
    private final String channelKey;
    private String signingSecret;
    private String defaultSource;
    private Long defaultProductCategoryId;
    private int rateLimitPerMin;
    private boolean enabled;
    private String remark;

    private InquiryWebhookChannel(
            Long id,
            String name,
            String channelKey,
            String signingSecret,
            String defaultSource,
            Long defaultProductCategoryId,
            int rateLimitPerMin,
            boolean enabled,
            String remark) {
        this.id = id;
        this.name = normalizeName(name);
        this.channelKey = normalizeChannelKey(channelKey);
        this.signingSecret = normalizeSecret(signingSecret);
        this.defaultSource = normalizeDefaultSource(defaultSource);
        this.defaultProductCategoryId = validateOptionalCategoryId(defaultProductCategoryId);
        this.rateLimitPerMin = validateRateLimit(rateLimitPerMin);
        this.enabled = enabled;
        this.remark = normalizeRemark(remark);
    }

    public static InquiryWebhookChannel create(
            String name,
            String channelKey,
            String signingSecret,
            String defaultSource,
            Long defaultProductCategoryId,
            Integer rateLimitPerMin,
            String remark) {
        int effectiveRateLimit = rateLimitPerMin == null ? DEFAULT_RATE_LIMIT : rateLimitPerMin;
        return new InquiryWebhookChannel(
                null,
                name,
                channelKey,
                signingSecret,
                defaultSource,
                defaultProductCategoryId,
                effectiveRateLimit,
                true,
                remark);
    }

    public static InquiryWebhookChannel reconstitute(
            long id,
            String name,
            String channelKey,
            String signingSecret,
            String defaultSource,
            Long defaultProductCategoryId,
            int rateLimitPerMin,
            boolean enabled,
            String remark) {
        if (id <= 0L) {
            throw new InvalidParameterException("Webhook 渠道 id 必须大于 0");
        }
        return new InquiryWebhookChannel(
                id,
                name,
                channelKey,
                signingSecret,
                defaultSource,
                defaultProductCategoryId,
                rateLimitPerMin,
                enabled,
                remark);
    }

    public void update(
            String name,
            String defaultSource,
            Long defaultProductCategoryId,
            Integer rateLimitPerMin,
            String remark) {
        this.name = normalizeName(name);
        this.defaultSource = normalizeDefaultSource(defaultSource);
        this.defaultProductCategoryId = validateOptionalCategoryId(defaultProductCategoryId);
        this.rateLimitPerMin = rateLimitPerMin == null ? DEFAULT_RATE_LIMIT : validateRateLimit(rateLimitPerMin);
        this.remark = normalizeRemark(remark);
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public void rotateSecret(String newSecret) {
        this.signingSecret = normalizeSecret(newSecret);
    }

    public String maskedSecret() {
        return maskSecret(signingSecret);
    }

    public static String maskSecret(String secret) {
        if (secret == null || secret.isBlank()) {
            return "whsec_****";
        }
        String trimmed = secret.trim();
        int keep = Math.min(6, trimmed.length());
        return "whsec_****" + trimmed.substring(trimmed.length() - keep);
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("Webhook 渠道尚未持久化，无法读取主键");
        }
        return id;
    }

    public String name() {
        return name;
    }

    public String channelKey() {
        return channelKey;
    }

    public String signingSecret() {
        return signingSecret;
    }

    public String defaultSource() {
        return defaultSource;
    }

    public Long defaultProductCategoryId() {
        return defaultProductCategoryId;
    }

    public int rateLimitPerMin() {
        return rateLimitPerMin;
    }

    public boolean enabled() {
        return enabled;
    }

    public String remark() {
        return remark;
    }

    private static String normalizeName(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("Webhook 渠道名称不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_NAME_LEN) {
            throw new InvalidParameterException("Webhook 渠道名称长度不能超过 " + MAX_NAME_LEN + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeChannelKey(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("Webhook 渠道标识 channelKey 不能为空");
        }
        String trimmed = raw.trim();
        if (!CHANNEL_KEY_PATTERN.matcher(trimmed).matches()) {
            throw new InvalidParameterException("channelKey 仅支持 2-64 位字母、数字、下划线与中划线");
        }
        return trimmed;
    }

    private static String normalizeSecret(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("Webhook 签名密钥不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_SECRET_LEN) {
            throw new InvalidParameterException("Webhook 签名密钥长度不能超过 " + MAX_SECRET_LEN + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeDefaultSource(String raw) {
        if (raw == null || raw.isBlank()) {
            return "WEBSITE_FORM";
        }
        String upper = raw.trim().toUpperCase(Locale.ROOT);
        if (!ALLOWED_SOURCES.contains(upper)) {
            throw new InvalidParameterException("defaultSource 仅支持 WEBSITE_FORM、PLATFORM 或 EMAIL");
        }
        return upper;
    }

    private static Long validateOptionalCategoryId(Long categoryId) {
        if (categoryId != null && categoryId <= 0L) {
            throw new InvalidParameterException("defaultProductCategoryId 必须大于 0");
        }
        return categoryId;
    }

    private static int validateRateLimit(int value) {
        if (value < MIN_RATE_LIMIT || value > MAX_RATE_LIMIT) {
            throw new InvalidParameterException("每分钟限流次数须在 " + MIN_RATE_LIMIT + " 至 " + MAX_RATE_LIMIT + " 之间");
        }
        return value;
    }

    private static String normalizeRemark(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_REMARK_LEN) {
            throw new InvalidParameterException("备注长度不能超过 " + MAX_REMARK_LEN + " 个字符");
        }
        return trimmed;
    }
}
