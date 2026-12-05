package com.codecodify.crm.core.modules.system.currency.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 固定汇率表：各币种相对主币种的兑换比例，每个币种最多一条。
 * 内聚“按币种取汇率”和“把某币种金额折算到主币种”的规则。
 */
public record ExchangeRates(List<ExchangeRate> items) {

    /** 拒绝重复币种并保存为不可变列表。 */
    public ExchangeRates {
        items = items == null ? List.of() : List.copyOf(items);
        Set<CurrencyCode> currencies = new HashSet<>();
        for (ExchangeRate item : items) {
            if (!currencies.add(item.currency())) {
                throw new BusinessException(SystemErrorCodes.CURRENCY_RATE_DUPLICATED);
            }
        }
    }

    /** 空汇率表。 */
    public static ExchangeRates empty() {
        return new ExchangeRates(List.of());
    }

    /** 是否维护了某币种的汇率。 */
    public boolean contains(CurrencyCode currency) {
        return rateOf(currency).isPresent();
    }

    /** 取某币种相对主币种的固定汇率；未维护时返回空。 */
    public Optional<BigDecimal> rateOf(CurrencyCode currency) {
        return items.stream()
                .filter(item -> item.currency().equals(currency))
                .map(ExchangeRate::rate)
                .findFirst();
    }

    /** 把以 currency 计的金额折算到主币种；该币种没有固定汇率时返回空，调用方据此标注“未折算”。 */
    public Optional<BigDecimal> convert(CurrencyCode currency, BigDecimal amount) {
        return rateOf(currency).map(rate -> amount.multiply(rate));
    }
}
