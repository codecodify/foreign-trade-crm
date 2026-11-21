package com.codecodify.crm.core.modules.customer.dedup.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.domain.model.CustomerNormalizer;
import com.codecodify.crm.core.modules.customer.profile.domain.model.PublicEmailDomains;

/**
 * 建档黑名单匹配维度类型：1 完整邮箱（EMAIL）、2 企业域名（DOMAIN）、3 规范化公司名（COMPANY_NAME）。
 * 内聚各维度的规范化与业务合法性校验（包含拒绝将公共邮箱域名加入域名黑名单的规则）。
 */
public enum BlacklistMatchType {

    EMAIL(1),
    DOMAIN(2),
    COMPANY_NAME(3);

    private static final int MAX_VALUE_LENGTH = 128;

    private final int code;

    BlacklistMatchType(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public static BlacklistMatchType fromCode(int code) {
        return switch (code) {
            case 1 -> EMAIL;
            case 2 -> DOMAIN;
            case 3 -> COMPANY_NAME;
            default -> throw new InvalidParameterException("matchType 只允许 1（邮箱）、2（域名）或 3（公司名）");
        };
    }

    /**
     * 按当前匹配类型规范化并校验输入值；
     * 若尝试将公共邮箱服务商域名加入 DOMAIN 类黑名单，直接抛出 BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN。
     */
    public String normalizeAndValidate(String rawValue) {
        if (rawValue == null || rawValue.isBlank()) {
            throw new InvalidParameterException("matchValue 不能为空");
        }
        if (rawValue.trim().length() > MAX_VALUE_LENGTH) {
            throw new InvalidParameterException("matchValue 长度不能超过 " + MAX_VALUE_LENGTH);
        }
        return switch (this) {
            case EMAIL -> normalizeAndValidateEmail(rawValue);
            case DOMAIN -> normalizeAndValidateDomain(rawValue);
            case COMPANY_NAME -> normalizeAndValidateCompanyName(rawValue);
        };
    }

    private static String normalizeAndValidateEmail(String rawValue) {
        String normalized = CustomerNormalizer.normalizeEmail(rawValue);
        if (normalized == null) {
            throw new InvalidParameterException("邮箱不能为空");
        }
        int at = normalized.indexOf('@');
        if (at <= 0 || at != normalized.lastIndexOf('@') || at == normalized.length() - 1) {
            throw new InvalidParameterException("黑名单邮箱格式不合法");
        }
        String domainPart = normalized.substring(at + 1);
        if (CustomerNormalizer.extractDomain(domainPart) == null) {
            throw new InvalidParameterException("黑名单邮箱域名格式不合法");
        }
        return normalized;
    }

    private static String normalizeAndValidateDomain(String rawValue) {
        String domain = CustomerNormalizer.extractDomain(rawValue);
        if (domain == null) {
            throw new InvalidParameterException("黑名单域名格式不合法");
        }
        if (PublicEmailDomains.isPublic(domain)) {
            throw new BusinessException(CustomerErrorCodes.BLACKLIST_PUBLIC_DOMAIN_FORBIDDEN);
        }
        return domain;
    }

    private static String normalizeAndValidateCompanyName(String rawValue) {
        String normalized = CustomerNormalizer.normalizeCompanyName(rawValue);
        if (normalized == null || normalized.isBlank()) {
            throw new InvalidParameterException("黑名单公司名规范化后不能为空");
        }
        return normalized;
    }
}
