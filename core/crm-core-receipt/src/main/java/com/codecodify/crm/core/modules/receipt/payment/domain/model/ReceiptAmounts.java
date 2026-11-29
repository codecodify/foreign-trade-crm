package com.codecodify.crm.core.modules.receipt.payment.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/**
 * 外贸回款单币种、到账汇率、回款金额、银行手续费与实收净额不可变值对象（对齐业务规则手册 §2.7 与 §3.8）。
 */
public record ReceiptAmounts(
        String currency,
        BigDecimal exchangeRate,
        BigDecimal amount,
        BigDecimal bankFeeAmount,
        BigDecimal netReceivedAmount) {

    public static final String DEFAULT_CURRENCY = "USD";
    public static final BigDecimal DEFAULT_EXCHANGE_RATE = new BigDecimal("1.000000");
    public static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.0000");

    public ReceiptAmounts {
        currency = normalizeCurrency(currency);
        exchangeRate = normalizeExchangeRate(exchangeRate);
        amount = normalizePositiveAmount("amount", amount);
        bankFeeAmount = normalizeNonNegativeAmount("bankFeeAmount", bankFeeAmount);
        if (bankFeeAmount.compareTo(amount) >= 0) {
            throw new InvalidParameterException("银行手续费 bankFeeAmount 必须小于回款金额 amount");
        }
        netReceivedAmount = amount.subtract(bankFeeAmount).setScale(4, RoundingMode.HALF_UP);
    }

    public static ReceiptAmounts of(
            String currency,
            BigDecimal exchangeRate,
            BigDecimal amount,
            BigDecimal bankFeeAmount) {
        return new ReceiptAmounts(currency, exchangeRate, amount, bankFeeAmount, ZERO_AMOUNT);
    }

    public static String normalizeCurrency(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CURRENCY;
        }
        String trimmed = raw.trim().toUpperCase(Locale.ROOT);
        if (trimmed.length() < 3 || trimmed.length() > 8) {
            throw new InvalidParameterException("币种编码长度须在 3 到 8 个字符之间");
        }
        for (int i = 0; i < trimmed.length(); i++) {
            char c = trimmed.charAt(i);
            if (c < 'A' || c > 'Z') {
                throw new InvalidParameterException("币种编码只能包含大写英文字母");
            }
        }
        return trimmed;
    }

    public static BigDecimal normalizeExchangeRate(BigDecimal raw) {
        if (raw == null) {
            return DEFAULT_EXCHANGE_RATE;
        }
        BigDecimal scaled = raw.setScale(6, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("到账汇率 exchangeRate 必须大于 0");
        }
        return scaled;
    }

    public static BigDecimal normalizePositiveAmount(String field, BigDecimal raw) {
        if (raw == null) {
            throw new InvalidParameterException(field + " 金额不能为空");
        }
        BigDecimal scaled = raw.setScale(4, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException(field + " 金额必须大于 0");
        }
        return scaled;
    }

    public static BigDecimal normalizeNonNegativeAmount(String field, BigDecimal raw) {
        if (raw == null) {
            return ZERO_AMOUNT;
        }
        BigDecimal scaled = raw.setScale(4, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidParameterException(field + " 金额不能为负数");
        }
        return scaled;
    }
}
