package com.codecodify.crm.core.modules.product.catalog.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 产品三级价格体系不可变值对象：
 * 统一封装定价主币种（currency）、基准销售价（basePrice）、销售底价（floorPrice）与核算成本价（costPrice），
 * 强制统一 4 位十进制定点数精度（HALF_UP），并在构造期守护“0 <= costPrice <= floorPrice <= basePrice”的价格红线不变量。
 */
public record ProductPricing(
        String currency,
        BigDecimal basePrice,
        BigDecimal floorPrice,
        BigDecimal costPrice) {

    public static final int PRICE_SCALE = 4;
    public static final String DEFAULT_CURRENCY = "USD";
    private static final Pattern CURRENCY_PATTERN = Pattern.compile("^[A-Z]{3}$");

    public ProductPricing {
        currency = normalizeAndValidateCurrency(currency);
        if (basePrice == null) {
            throw new InvalidParameterException("基准销售单价 basePrice 不能为空");
        }
        basePrice = scaleMoney(basePrice);
        floorPrice = scaleMoney(floorPrice);
        costPrice = scaleMoney(costPrice);

        if (basePrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED);
        }
        if (floorPrice != null) {
            if (floorPrice.compareTo(BigDecimal.ZERO) < 0 || floorPrice.compareTo(basePrice) > 0) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED);
            }
        }
        if (costPrice != null) {
            if (costPrice.compareTo(BigDecimal.ZERO) < 0 || costPrice.compareTo(basePrice) > 0) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED);
            }
            if (floorPrice != null && costPrice.compareTo(floorPrice) > 0) {
                throw new BusinessException(ProductErrorCodes.PRODUCT_PRICE_INVARIANT_VIOLATED);
            }
        }
    }

    /** 判断给定的拟报单价是否低于该产品的销售底价（未设置底价时返回 false）。 */
    public boolean isBelowFloorPrice(BigDecimal quotedUnitPrice) {
        if (quotedUnitPrice == null) {
            throw new InvalidParameterException("拟报单价 quotedUnitPrice 不能为空");
        }
        BigDecimal scaledQuote = scaleMoney(quotedUnitPrice);
        if (scaledQuote.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidParameterException("拟报单价不能为负数");
        }
        return floorPrice != null && scaledQuote.compareTo(floorPrice) < 0;
    }

    public static BigDecimal scaleMoney(BigDecimal raw) {
        return raw == null ? null : raw.setScale(PRICE_SCALE, RoundingMode.HALF_UP);
    }

    public static String normalizeAndValidateCurrency(String raw) {
        if (raw == null || raw.isBlank()) {
            return DEFAULT_CURRENCY;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!CURRENCY_PATTERN.matcher(normalized).matches()) {
            throw new InvalidParameterException("currency 必须是 3 位大写 ISO 货币代码，如 USD、CNY、EUR");
        }
        return normalized;
    }
}
