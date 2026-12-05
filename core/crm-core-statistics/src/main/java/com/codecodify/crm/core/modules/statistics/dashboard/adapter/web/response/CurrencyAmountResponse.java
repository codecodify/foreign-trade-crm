package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CurrencyAmountItemView;

import java.math.BigDecimal;

/**
 * 同一币种的单据汇总。
 *
 * @param amount             按该币种计的金额
 * @param mainCurrencyAmount 按各单据建单（或到账）时锁定的汇率折算到主币种的金额
 */
public record CurrencyAmountResponse(
        String currency, long count, BigDecimal amount, BigDecimal mainCurrencyAmount) {

    public static CurrencyAmountResponse from(CurrencyAmountItemView view) {
        return new CurrencyAmountResponse(
                view.currency(), view.count(), view.amount(), view.mainCurrencyAmount());
    }
}
