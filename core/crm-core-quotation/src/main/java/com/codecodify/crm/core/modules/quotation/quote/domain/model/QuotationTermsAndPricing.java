package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * 报价单商务条款、建单时汇率与整单金额不可变值对象：
 * 内聚币种（{@code currency}）、单据汇率（{@code exchangeRate}，建单时锁定，{@code DECIMAL(18,6)}）、
 * 贸易术语（{@link TradeIncoterm}）、有效期（{@code validUntil}）、整单折扣百分比（{@code discountPercent}）、
 * 运费（{@code freightAmount}）、保险费（{@code insuranceAmount}）、
 * 产品货值小计（{@code itemsTotalAmount}）、报价总金额（{@code totalAmount}）与是否触发审批红线（{@code approvalRequired}）。
 */
public record QuotationTermsAndPricing(
        String currency,
        BigDecimal exchangeRate,
        TradeIncoterm incoterm,
        LocalDate validUntil,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        BigDecimal itemsTotalAmount,
        BigDecimal totalAmount,
        boolean approvalRequired) {

    public static final int MONEY_SCALE = 4;
    public static final int RATE_SCALE = 6;
    public static final int PERCENT_SCALE = 2;
    public static final String DEFAULT_CURRENCY = "USD";
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3,8}$");
    private static final BigDecimal ONE_HUNDRED = new BigDecimal("100.00");

    public QuotationTermsAndPricing {
        currency = normalizeCurrency(currency);
        exchangeRate = normalizeExchangeRate(exchangeRate);
        incoterm = incoterm == null ? TradeIncoterm.FOB : incoterm;
        Objects.requireNonNull(validUntil, "validUntil 不能为空");
        discountPercent = normalizeDiscountPercent(discountPercent);
        freightAmount = normalizeNonNegativeAmount(freightAmount, "freightAmount");
        insuranceAmount = normalizeNonNegativeAmount(insuranceAmount, "insuranceAmount");
        itemsTotalAmount = normalizeNonNegativeAmount(itemsTotalAmount, "itemsTotalAmount");
        totalAmount = normalizeNonNegativeAmount(totalAmount, "totalAmount");
    }

    public static BigDecimal scaleMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                : value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal scaleExchangeRate(BigDecimal value) {
        return value == null
                ? BigDecimal.ONE.setScale(RATE_SCALE, RoundingMode.HALF_UP)
                : value.setScale(RATE_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal scalePercent(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(PERCENT_SCALE, RoundingMode.HALF_UP)
                : value.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
    }

    public static BigDecimal normalizeNonNegativeAmount(BigDecimal raw, String field) {
        if (raw == null) {
            return BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal scaled = raw.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidParameterException(field + " 不能为负数");
        }
        if (scaled.precision() - scaled.scale() > 14) {
            throw new InvalidParameterException(field + " 整数位超出 DECIMAL(18,4) 上限");
        }
        return scaled;
    }

    public static BigDecimal normalizeExchangeRate(BigDecimal raw) {
        if (raw == null) {
            return BigDecimal.ONE.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal scaled = raw.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("exchangeRate 建单时汇率必须大于 0");
        }
        if (scaled.precision() - scaled.scale() > 12) {
            throw new InvalidParameterException("exchangeRate 整数位超出 DECIMAL(18,6) 上限");
        }
        return scaled;
    }

    public static BigDecimal normalizeDiscountPercent(BigDecimal raw) {
        if (raw == null) {
            return BigDecimal.ZERO.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
        }
        BigDecimal scaled = raw.setScale(PERCENT_SCALE, RoundingMode.HALF_UP);
        if (scaled.compareTo(BigDecimal.ZERO) < 0 || scaled.compareTo(ONE_HUNDRED) > 0) {
            throw new InvalidParameterException("discountPercent 整单折扣率必须在 0.00 到 100.00 之间");
        }
        return scaled;
    }

    private static String normalizeCurrency(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CURRENCY;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException("currency 必须为 3~8 位大写英文字母（如 USD、EUR、CNY）");
        }
        return normalized;
    }
}
