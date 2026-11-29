package com.codecodify.crm.core.modules.lead.lead.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 线索联系人与联系方式不可变值对象：
 * 统一封装联系人姓名、职位、邮箱（小写化）、电话、WhatsApp、网址与国家/地区代码（大写化）的校验与归一化。
 */
public record LeadContactProfile(
        String contactName,
        String contactTitle,
        String email,
        String mobile,
        String whatsapp,
        String website,
        String countryCode) {

    private static final int MAX_CONTACT_NAME_LEN = 128;
    private static final int MAX_CONTACT_TITLE_LEN = 128;
    private static final int MAX_EMAIL_LEN = 255;
    private static final int MAX_PHONE_LEN = 64;
    private static final int MAX_WEBSITE_LEN = 255;
    private static final int MAX_COUNTRY_CODE_LEN = 16;

    public LeadContactProfile {
        contactName = normalizeOptional(contactName, "contactName", MAX_CONTACT_NAME_LEN);
        contactTitle = normalizeOptional(contactTitle, "contactTitle", MAX_CONTACT_TITLE_LEN);
        email = normalizeEmail(email);
        mobile = normalizeOptional(mobile, "mobile", MAX_PHONE_LEN);
        whatsapp = normalizeOptional(whatsapp, "whatsapp", MAX_PHONE_LEN);
        website = normalizeOptional(website, "website", MAX_WEBSITE_LEN);
        countryCode = normalizeCountryCode(countryCode);
    }

    /** 判断线索是否包含任何联系人或联系方式信息（用于转客户时决定是否自动创建首位主联系人）。 */
    public boolean hasAnyContactInfo() {
        return contactName != null || email != null || mobile != null || whatsapp != null;
    }

    private static String normalizeEmail(String raw) {
        String trimmed = normalizeOptional(raw, "email", MAX_EMAIL_LEN);
        if (trimmed == null) {
            return null;
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        int atIndex = lower.indexOf('@');
        if (atIndex <= 0 || atIndex >= lower.length() - 1 || lower.indexOf('@', atIndex + 1) >= 0) {
            throw new InvalidParameterException("email 格式不合法");
        }
        return lower;
    }

    private static String normalizeCountryCode(String raw) {
        String trimmed = normalizeOptional(raw, "countryCode", MAX_COUNTRY_CODE_LEN);
        return trimmed == null ? null : trimmed.toUpperCase(Locale.ROOT);
    }

    private static String normalizeOptional(String raw, String field, int maxLength) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLength) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLength + " 个字符");
        }
        return trimmed;
    }
}
