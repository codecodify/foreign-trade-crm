package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸回款收款结算方式枚举。
 */
public enum ReceiptPaymentMethod {

    /** 电汇（Telegraphic Transfer, T/T）。 */
    TT,

    /** 信用证（Letter of Credit, L/C）。 */
    LC,

    /** 付款交单托收（Documents against Payment, D/P）。 */
    DP,

    /** PayPal。 */
    PAYPAL,

    /** 国际信用卡。 */
    CREDIT_CARD,

    /** 其他收款方式。 */
    OTHER;

    public static ReceiptPaymentMethod fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("收款方式 paymentMethod 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "TT" -> TT;
            case "LC" -> LC;
            case "DP" -> DP;
            case "PAYPAL" -> PAYPAL;
            case "CREDIT_CARD" -> CREDIT_CARD;
            case "OTHER" -> OTHER;
            default -> throw new InvalidParameterException("不支持的外贸收款方式：" + raw);
        };
    }

    public static ReceiptPaymentMethod fromCodeOrDefault(String raw) {
        return (raw == null || raw.isBlank()) ? TT : fromCode(raw);
    }
}
