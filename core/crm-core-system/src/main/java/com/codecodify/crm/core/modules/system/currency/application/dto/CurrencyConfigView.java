package com.codecodify.crm.core.modules.system.currency.application.dto;

import java.util.List;

/**
 * 企业币种设置只读视图。
 *
 * @param mainCurrency 主币种（ISO 4217 代码）；尚未设置时为 null
 * @param fixedRates   固定汇率，按币种升序；主币种尚未设置时为空
 */
public record CurrencyConfigView(String mainCurrency, List<ExchangeRateView> fixedRates) {

    public CurrencyConfigView {
        fixedRates = fixedRates == null ? List.of() : List.copyOf(fixedRates);
    }
}
