package com.codecodify.crm.core.modules.system.currency.application.dto;

import java.util.List;

/**
 * 更新企业币种设置命令。
 *
 * @param mainCurrency 主币种；为 null 表示本次不设置主币种
 * @param fixedRates   固定汇率全量列表，为 null 表示本次不修改汇率；传空列表表示清空
 */
public record CurrencyConfigUpdateCommand(String mainCurrency, List<ExchangeRateView> fixedRates) {

    public CurrencyConfigUpdateCommand {
        fixedRates = fixedRates == null ? null : List.copyOf(fixedRates);
    }
}
