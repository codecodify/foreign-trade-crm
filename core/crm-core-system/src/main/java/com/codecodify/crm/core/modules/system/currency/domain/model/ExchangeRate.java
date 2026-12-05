package com.codecodify.crm.core.modules.system.currency.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 一条固定汇率：1 单位该币种可兑换的主币种金额。
 *
 * @param currency 币种
 * @param rate     汇率，必须大于 0，统一保留 6 位小数（超出部分四舍五入），与存储精度一致
 */
public record ExchangeRate(CurrencyCode currency, BigDecimal rate) {

    private static final int RATE_SCALE = 6;
    private static final int RATE_INTEGER_DIGITS = 12;

    /** 校验汇率大于 0、整数位不超存储精度，并统一小数位。 */
    public ExchangeRate {
        if (currency == null) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_CODE_INVALID);
        }
        if (rate == null || rate.signum() <= 0) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_RATE_INVALID);
        }
        BigDecimal normalized = rate.setScale(RATE_SCALE, RoundingMode.HALF_UP);
        if (normalized.precision() - normalized.scale() > RATE_INTEGER_DIGITS) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_RATE_INVALID);
        }
        rate = normalized;
    }

    /** 以给定汇率构造，供持久化恢复与请求绑定使用。 */
    public static ExchangeRate of(String currency, BigDecimal rate) {
        return new ExchangeRate(CurrencyCode.parse(currency), rate);
    }
}
