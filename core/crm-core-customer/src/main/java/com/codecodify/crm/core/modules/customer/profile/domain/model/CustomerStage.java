package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 客户阶段枚举：POTENTIAL（潜在）、INQUIRY（询盘）、SAMPLE（样品）、DEAL（成交）、REPURCHASE（复购）。
 */
public enum CustomerStage {
    POTENTIAL,
    INQUIRY,
    SAMPLE,
    DEAL,
    REPURCHASE;

    /** 解析客户阶段编码，为空时回退默认 POTENTIAL。 */
    public static CustomerStage fromCodeOrDefault(String code) {
        return (code == null || code.isBlank()) ? POTENTIAL : fromCode(code);
    }

    /** 严格解析客户阶段编码，非法值抛出参数异常。 */
    public static CustomerStage fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new InvalidParameterException("stage 不能为空");
        }
        try {
            return CustomerStage.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException _) {
            throw new InvalidParameterException("stage 只允许 POTENTIAL、INQUIRY、SAMPLE、DEAL、REPURCHASE");
        }
    }
}
