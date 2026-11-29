package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸回款与回款计划款项类型枚举（对齐业务规则手册 §2.7）。
 */
public enum ReceiptPaymentType {

    /** 定金 / 预付款。 */
    DEPOSIT,

    /** 中期进度款。 */
    INTERIM,

    /** 尾款 / 出运前或见提单付余款。 */
    BALANCE;

    public static ReceiptPaymentType fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("款项类型 paymentType 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "DEPOSIT" -> DEPOSIT;
            case "INTERIM" -> INTERIM;
            case "BALANCE" -> BALANCE;
            default -> throw new InvalidParameterException("不支持的回款款项类型：" + raw);
        };
    }

    public static ReceiptPaymentType fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? DEPOSIT : fromCode(raw);
    }
}
