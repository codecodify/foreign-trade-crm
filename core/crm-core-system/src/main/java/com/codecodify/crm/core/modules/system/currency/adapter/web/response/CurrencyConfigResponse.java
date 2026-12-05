package com.codecodify.crm.core.modules.system.currency.adapter.web.response;

import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 企业币种设置响应。
 *
 * @param mainCurrency 主币种（ISO 4217 代码）；尚未设置时为 null
 * @param fixedRates   固定汇率，按币种升序
 */
public record CurrencyConfigResponse(String mainCurrency, List<FixedRateResponse> fixedRates) {

    /** 应用视图转响应。 */
    public static CurrencyConfigResponse from(CurrencyConfigView view) {
        return new CurrencyConfigResponse(
                view.mainCurrency(),
                view.fixedRates().stream()
                        .map(item -> new FixedRateResponse(item.currency(), item.rate()))
                        .toList());
    }

    /**
     * 一条固定汇率。
     *
     * @param currency 币种（ISO 4217 代码）
     * @param rate     1 单位该币种可兑换的主币种金额
     */
    public record FixedRateResponse(String currency, BigDecimal rate) {
    }
}
