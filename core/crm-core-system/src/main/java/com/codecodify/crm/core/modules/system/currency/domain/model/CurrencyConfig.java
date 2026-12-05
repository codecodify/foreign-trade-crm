package com.codecodify.crm.core.modules.system.currency.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.util.Objects;

/**
 * 企业币种设置（全局只有一份）：主币种与各币种相对主币种的固定汇率。
 * 主币种只允许设置一次——订单、报价单、回款上锁定的汇率都是相对主币种的，修改会让历史单据的折算金额失真。
 *
 * @param mainCurrency 主币种；尚未设置时为 null
 * @param fixedRates   固定汇率表，不包含主币种自身
 */
public record CurrencyConfig(CurrencyCode mainCurrency, ExchangeRates fixedRates) {

    /** 固定汇率不能包含主币种自身（主币种对自身的汇率恒为 1）。 */
    public CurrencyConfig {
        Objects.requireNonNull(fixedRates, "fixedRates 不能为空");
        if (mainCurrency != null && fixedRates.contains(mainCurrency)) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_RATE_FOR_MAIN);
        }
    }

    /** 尚未设置主币种的初始状态。 */
    public static CurrencyConfig initial() {
        return new CurrencyConfig(null, ExchangeRates.empty());
    }

    /**
     * 首次设置主币种。已设置时，重复提交同一币种视为未修改，换成别的币种会被拒绝。
     */
    public CurrencyConfig withMainCurrency(CurrencyCode currency) {
        Objects.requireNonNull(currency, "mainCurrency 不能为空");
        if (mainCurrency != null && !mainCurrency.equals(currency)) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_MAIN_ALREADY_SET);
        }
        return mainCurrency == null ? new CurrencyConfig(currency, fixedRates) : this;
    }

    /**
     * 用给定汇率整体替换固定汇率。汇率都相对主币种，所以主币种未设置时不允许维护汇率（清空除外）。
     */
    public CurrencyConfig withFixedRates(ExchangeRates rates) {
        Objects.requireNonNull(rates, "fixedRates 不能为空");
        if (mainCurrency == null && !rates.items().isEmpty()) {
            throw new BusinessException(SystemErrorCodes.CURRENCY_MAIN_REQUIRED);
        }
        return new CurrencyConfig(mainCurrency, rates);
    }
}
