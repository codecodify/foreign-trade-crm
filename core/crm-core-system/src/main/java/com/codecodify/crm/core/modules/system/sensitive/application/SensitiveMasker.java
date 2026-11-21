package com.codecodify.crm.core.modules.system.sensitive.application;

import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 敏感字段静态打码工具。
 * <p>{@code null} 保持返回 {@code null}；空白及非标准格式采用保守打码，绝不回吐原文。
 */
public final class SensitiveMasker {

    private static final String MASK_FALLBACK = "****";
    private static final Pattern WHATSAPP_PREFIX = Pattern.compile("^(\\+\\d{1,4})\\s+(.+)$");

    private SensitiveMasker() {
    }

    /** 按敏感类型对明文值执行静态打码。 */
    public static String mask(SensitiveType type, String value) {
        if (value == null) {
            return null;
        }
        if (type == null || value.isBlank()) {
            return MASK_FALLBACK;
        }
        return switch (type) {
            case MOBILE -> maskPhone(value);
            case WHATSAPP -> maskWhatsapp(value);
            case EMAIL -> maskEmail(value);
            case BANK_ACCOUNT, ID_CARD -> maskFixedEnds(value);
        };
    }

    private static String maskPhone(String raw) {
        String trimmed = raw.trim();
        int len = trimmed.length();
        if (len >= 7) {
            return trimmed.substring(0, 3) + MASK_FALLBACK + trimmed.substring(len - 4);
        }
        if (len >= 3) {
            return trimmed.charAt(0) + MASK_FALLBACK + trimmed.charAt(len - 1);
        }
        return MASK_FALLBACK;
    }

    private static String maskWhatsapp(String raw) {
        String trimmed = raw.trim();
        Matcher matcher = WHATSAPP_PREFIX.matcher(trimmed);
        if (matcher.matches()) {
            return matcher.group(1) + " " + maskPhone(matcher.group(2));
        }
        return maskPhone(trimmed);
    }

    private static String maskEmail(String raw) {
        String trimmed = raw.trim();
        int atIndex = trimmed.indexOf('@');
        if (atIndex <= 0 || atIndex >= trimmed.length() - 1 || atIndex != trimmed.lastIndexOf('@')) {
            return MASK_FALLBACK;
        }
        return trimmed.charAt(0) + "***" + trimmed.substring(atIndex);
    }

    private static String maskFixedEnds(String raw) {
        String trimmed = raw.trim();
        int len = trimmed.length();
        if (len >= 8) {
            return trimmed.substring(0, 3) + MASK_FALLBACK + trimmed.substring(len - 4);
        }
        if (len >= 3) {
            return trimmed.charAt(0) + MASK_FALLBACK + trimmed.charAt(len - 1);
        }
        return MASK_FALLBACK;
    }
}
