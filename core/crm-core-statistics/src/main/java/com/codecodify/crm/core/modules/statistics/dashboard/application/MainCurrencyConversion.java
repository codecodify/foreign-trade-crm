package com.codecodify.crm.core.modules.statistics.dashboard.application;

import com.codecodify.crm.core.modules.system.api.currency.CurrencyConfigDto;
import com.codecodify.crm.core.modules.system.api.currency.ExchangeRateDto;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * 看板折算主币种时用到的企业币种设置。
 * 订单、回款在各自单据上锁定了汇率，折算金额由业务域的统计语句直接算好；
 * 商机没有单据汇率，看板用这里的固定汇率把各币种金额折算到主币种。
 *
 * @param mainCurrency 主币种代码；企业尚未设置时为 null
 * @param fixedRates  各币种相对主币种的固定汇率（不含主币种自身）
 */
record MainCurrencyConversion(String mainCurrency, Map<String, BigDecimal> fixedRates) {

    MainCurrencyConversion {
        fixedRates = fixedRates == null ? Map.of() : Map.copyOf(fixedRates);
    }

    /** 由企业币种设置构造；设置为空时按“主币种未设置、没有固定汇率”处理。 */
    static MainCurrencyConversion from(CurrencyConfigDto config) {
        if (config == null) {
            return new MainCurrencyConversion(null, Map.of());
        }
        Map<String, BigDecimal> rates = new HashMap<>();
        for (ExchangeRateDto rate : config.fixedRates()) {
            if (rate.rate() != null) {
                rates.put(rate.currency(), rate.rate());
            }
        }
        return new MainCurrencyConversion(config.mainCurrency(), rates);
    }

    /** 某币种折算到主币种所用的汇率：主币种自身恒为 1，未维护固定汇率的币种返回空。 */
    Optional<BigDecimal> rateOf(String currency) {
        if (currency == null) {
            return Optional.empty();
        }
        if (currency.equals(mainCurrency)) {
            return Optional.of(BigDecimal.ONE);
        }
        return Optional.ofNullable(fixedRates.get(currency));
    }
}
