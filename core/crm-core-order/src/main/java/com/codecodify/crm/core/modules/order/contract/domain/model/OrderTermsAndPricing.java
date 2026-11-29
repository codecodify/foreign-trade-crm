package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;

/**
 * 销售订单贸易条款、建单时汇率与整单价格汇总不可变值对象。
 */
public record OrderTermsAndPricing(
        String currency,
        BigDecimal exchangeRate,
        OrderIncoterm incoterm,
        String paymentTerms,
        LocalDate orderDate,
        LocalDate deliveryDate,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount) {

    public static final String DEFAULT_CURRENCY = "USD";
    public static final BigDecimal DEFAULT_EXCHANGE_RATE = new BigDecimal("1.000000");
    public static final BigDecimal ZERO_AMOUNT = new BigDecimal("0.0000");
    public static final BigDecimal ZERO_PERCENT = new BigDecimal("0.00");
    private static final BigDecimal MAX_PERCENT = new BigDecimal("100.00");

    public OrderTermsAndPricing {
        currency = normalizeCurrency(currency);
        exchangeRate = normalizeExchangeRate(exchangeRate);
        incoterm = Objects.requireNonNull(incoterm, "贸易术语 incoterm 不能为空");
        paymentTerms = normalizePaymentTerms(paymentTerms);
        orderDate = Objects.requireNonNull(orderDate, "订单签约日期 orderDate 不能为空");
        if (deliveryDate != null && deliveryDate.isBefore(orderDate)) {
            throw new InvalidParameterException("约定交货日期 deliveryDate 不能早于签约日期 orderDate");
        }
        discountPercent = normalizeDiscountPercent(discountPercent);
        freightAmount = normalizeNonNegativeAmount("freightAmount", freightAmount);
        insuranceAmount = normalizeNonNegativeAmount("insuranceAmount", insuranceAmount);
        itemsTotalAmount = normalizeNonNegativeAmount("itemsTotalAmount", itemsTotalAmount);
        totalAmount = normalizeNonNegativeAmount("totalAmount", totalAmount);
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
            throw new InvalidParameterException("汇率 exchangeRate 必须大于 0");
        }
        return scaled;
    }

    public static BigDecimal normalizeDiscountPercent(BigDecimal raw) {
        if (raw == null) {
            return ZERO_PERCENT;
        }
        BigDecimal scaled = raw.setScale(2, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0 || scaled.compareTo(MAX_PERCENT) > 0) {
            throw new InvalidParameterException("整单折扣百分比须在 0.00 到 100.00 之间");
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

    private static String normalizePaymentTerms(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 255) {
            throw new InvalidParameterException("付款条件 paymentTerms 长度不能超过 255 个字符");
        }
        return trimmed;
    }
}
