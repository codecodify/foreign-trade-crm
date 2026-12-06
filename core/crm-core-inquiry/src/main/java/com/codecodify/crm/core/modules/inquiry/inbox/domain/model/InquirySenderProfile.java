package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 询盘发件人资料与联系方式不可变值对象：
 * 统一封装公司名、联系人、邮箱（小写化）、电话、WhatsApp、网址与国家/地区代码（大写化）的校验与归一化。
 */
public record InquirySenderProfile(
        String companyName,
        String contactName,
        String email,
        String mobile,
        String whatsapp,
        String website,
        String countryCode) {

    private static final int MAX_COMPANY_NAME_LEN = 255;
    private static final int MAX_CONTACT_NAME_LEN = 128;
    private static final int MAX_EMAIL_LEN = 255;
    private static final int MAX_PHONE_LEN = 64;
    private static final int MAX_WEBSITE_LEN = 255;
    private static final int MAX_COUNTRY_CODE_LEN = 16;

    public InquirySenderProfile {
        companyName = normalizeOptional(companyName, "companyName", MAX_COMPANY_NAME_LEN);
        contactName = normalizeOptional(contactName, "contactName", MAX_CONTACT_NAME_LEN);
        email = normalizeEmail(email);
        mobile = normalizeOptional(mobile, "mobile", MAX_PHONE_LEN);
        whatsapp = normalizeOptional(whatsapp, "whatsapp", MAX_PHONE_LEN);
        website = normalizeOptional(website, "website", MAX_WEBSITE_LEN);
        countryCode = normalizeCountryCode(countryCode);
    }

    /** 提取转化为线索时的默认名称（优先取公司名，其次联系人姓名，最后取邮箱或默认标题）。 */
    public String resolveLeadNameOrDefault(String fallbackSubject) {
        if (companyName != null) {
            return companyName;
        }
        if (contactName != null) {
            return contactName;
        }
        if (email != null) {
            return email;
        }
        return (fallbackSubject != null && !fallbackSubject.isBlank())
                ? fallbackSubject.trim()
                : "未知询盘客户";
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
