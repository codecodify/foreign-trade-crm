package com.codecodify.crm.core.modules.opportunity.pipeline.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 商机金额与加权收入预测不可变值对象：
 * 内聚报价币种（{@code currency}）、预计成单金额（{@code expectedAmount}，{@code DECIMAL(18,4)}）、
 * 阶段赢率百分比（{@code winRate}，{@code 0..100}）、预计成单日期（{@code expectedCloseDate}）
 * 以及加权预测金额（{@code expectedAmount * winRate / 100}）计算。
 */
public record OpportunityForecast(
        String currency,
        BigDecimal expectedAmount,
        int winRate,
        LocalDate expectedCloseDate) {

    public static final int MONEY_SCALE = 4;
    public static final String DEFAULT_CURRENCY = "USD";
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3,8}$");
    private static final BigDecimal ONE_HUNDRED = BigDecimal.valueOf(100);

    public OpportunityForecast {
        currency = normalizeCurrency(currency);
        expectedAmount = normalizeNonNegativeAmount(expectedAmount, "expectedAmount");
        if (winRate < 0 || winRate > 100) {
            throw new InvalidParameterException("winRate 必须在 0 到 100 之间");
        }
    }

    /** 计算加权预测金额（expectedAmount × winRate / 100，保留 4 位小数四舍五入）。 */
    public BigDecimal weightedAmount() {
        return expectedAmount
                .multiply(BigDecimal.valueOf(winRate))
                .divide(ONE_HUNDRED, MONEY_SCALE, RoundingMode.HALF_UP);
    }

    public OpportunityForecast withWinRate(int nextWinRate) {
        return new OpportunityForecast(currency, expectedAmount, nextWinRate, expectedCloseDate);
    }

    public OpportunityForecast withExpectedAmount(BigDecimal nextAmount) {
        return new OpportunityForecast(currency, nextAmount, winRate, expectedCloseDate);
    }

    public static BigDecimal scaleMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(MONEY_SCALE, RoundingMode.HALF_UP)
                : value.setScale(MONEY_SCALE, RoundingMode.HALF_UP);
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
