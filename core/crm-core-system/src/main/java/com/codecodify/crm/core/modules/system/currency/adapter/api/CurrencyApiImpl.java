package com.codecodify.crm.core.modules.system.currency.adapter.api;

import com.codecodify.crm.core.modules.system.api.currency.CurrencyApi;
import com.codecodify.crm.core.modules.system.api.currency.CurrencyConfigDto;
import com.codecodify.crm.core.modules.system.api.currency.ExchangeRateDto;
import com.codecodify.crm.core.modules.system.currency.application.CurrencyConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 企业币种设置公开 API 适配，把内部视图转换为跨模块 DTO。 */
@Service
@RequiredArgsConstructor
public class CurrencyApiImpl implements CurrencyApi {

    /** 企业币种设置应用服务。 */
    private final CurrencyConfigService currencyConfigService;

    /** 读取企业币种设置，返回不可变的汇率列表。 */
    @Override
    public CurrencyConfigDto getCurrencyConfig() {
        var view = currencyConfigService.getConfig();
        return new CurrencyConfigDto(
                view.mainCurrency(),
                view.fixedRates().stream()
                        .map(item -> new ExchangeRateDto(item.currency(), item.rate()))
                        .toList());
    }
}
