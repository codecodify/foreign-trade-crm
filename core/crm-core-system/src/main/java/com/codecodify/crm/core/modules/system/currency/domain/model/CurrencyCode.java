package com.codecodify.crm.core.modules.system.currency.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.util.Currency;
import java.util.Locale;
import java.util.Set;

/** 币种代码值对象：3 位大写 ISO 4217 代码（如 CNY、USD），用来挡住 RMB、USDD 这类误填。 */
public record CurrencyCode(String value) {

    /** JDK 认识的全部 ISO 4217 币种；格式合法但不在其中的三位代码同样视为无效。 */
    private static final Set<Currency> KNOWN_CODES = Currency.getAvailableCurrencies();

    /** 校验格式与币种是否真实存在后构造币种代码。 */
    public CurrencyCode {
        if (value == null || !value.matches("[A-Z]{3}") || !isKnownIsoCode(value)) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_CODE_INVALID);
        }
    }

    /** 解析用户输入：去掉首尾空白并转为大写后再校验。 */
    public static CurrencyCode parse(String raw) {
        return new CurrencyCode(raw == null ? null : raw.trim().toUpperCase(Locale.ROOT));
    }

    private static boolean isKnownIsoCode(String code) {
        try {
            return KNOWN_CODES.contains(Currency.getInstance(code));
        } catch (IllegalArgumentException _) {
            return false;
        }
    }
}
