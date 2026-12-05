package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 同一币种的单据汇总。
 */
public record CurrencyAmountItemView(String currency, long count, BigDecimal amount) {
}
