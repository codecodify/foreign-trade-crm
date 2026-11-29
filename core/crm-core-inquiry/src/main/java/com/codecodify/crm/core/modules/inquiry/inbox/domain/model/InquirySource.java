package com.codecodify.crm.core.modules.inquiry.inbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸询盘来源渠道枚举（对齐业务规则手册 §1、§3.1）：
 * <ul>
 *     <li>{@link #WEBSITE_FORM} - 独立站表单接入</li>
 *     <li>{@link #EMAIL} - 企业邮箱来信</li>
 *     <li>{@link #PLATFORM} - 跨境电商平台询盘</li>
 *     <li>{@link #MANUAL} - 人工手动录入（默认直接归录入人，不走自动分配规则）</li>
 * </ul>
 */
public enum InquirySource {

    WEBSITE_FORM,
    EMAIL,
    PLATFORM,
    MANUAL;

    public static InquirySource fromCodeOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return MANUAL;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "WEBSITE_FORM", "WEBSITE" -> WEBSITE_FORM;
            case "EMAIL" -> EMAIL;
            case "PLATFORM", "ALIBABA" -> PLATFORM;
            case "MANUAL" -> MANUAL;
            default -> throw new InvalidParameterException(
                    "source 非法，仅支持 WEBSITE_FORM、EMAIL、PLATFORM、MANUAL");
        };
    }

    public boolean isManual() {
        return this == MANUAL;
    }
}
