package com.codecodify.crm.core.modules.customer.profile.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 客户等级枚举：A（重点成交大客）、B（普通成交客户）、C（销售跟进中）、D（长期培育/展会待开发）、E（资质一般）。
 */
public enum CustomerLevel {
    A,
    B,
    C,
    D,
    E;

    /** 解析客户等级编码，为空时回退默认 C。 */
    public static CustomerLevel fromCodeOrDefault(String code) {
        return (code == null || code.isBlank()) ? C : fromCode(code);
    }

    /** 严格解析客户等级编码，非法值抛出参数异常。 */
    public static CustomerLevel fromCode(String code) {
        if (code == null || code.isBlank()) {
            throw new InvalidParameterException("level 不能为空");
        }
        try {
            return CustomerLevel.valueOf(code.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException _) {
            throw new InvalidParameterException("level 只允许 A、B、C、D、E");
        }
    }

    /** 当前等级是否低于 B（即 C、D、E），用于首次成交时自动升级至 B。 */
    public boolean isLowerThanB() {
        return this == C || this == D || this == E;
    }

    /** 首次成交时的等级跃迁规则：低于 B 级自动提升为 B 级，A/B 级保持不变。 */
    public CustomerLevel upgradeOnFirstDeal() {
        return isLowerThanB() ? B : this;
    }

    /** 返回两个等级中优先级更高的等级（A > B > C > D > E）。 */
    public CustomerLevel higherOf(CustomerLevel other) {
        if (other == null) {
            return this;
        }
        return this.ordinal() <= other.ordinal() ? this : other;
    }
}
