package com.codecodify.crm.core.modules.system.api.currency;

import java.math.BigDecimal;
import java.util.List;

/**
 * 跨模块读取的企业币种设置：主币种与各币种相对主币种的固定汇率。
 * 订单、报价单、回款在各自单据上锁定建单（或到账）时的汇率；没有单据汇率的场景（如商机金额）用这里的固定汇率折算。
 *
 * @param mainCurrency 主币种（ISO 4217 代码，如 CNY、USD）；尚未设置时为 null
 * @param fixedRates   固定汇率，按币种升序；主币种尚未设置时一定为空
 */
public record CurrencyConfigDto(String mainCurrency, List<ExchangeRateDto> fixedRates) {

    public CurrencyConfigDto {
        fixedRates = fixedRates == null ? List.of() : List.copyOf(fixedRates);
    }
}
