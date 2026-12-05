package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.CurrencyAmountItemView;

import java.math.BigDecimal;

/**
 * 同一币种的单据汇总。
 */
public record CurrencyAmountResponse(String currency, long count, BigDecimal amount) {

    public static CurrencyAmountResponse from(CurrencyAmountItemView view) {
        return new CurrencyAmountResponse(view.currency(), view.count(), view.amount());
    }
}
