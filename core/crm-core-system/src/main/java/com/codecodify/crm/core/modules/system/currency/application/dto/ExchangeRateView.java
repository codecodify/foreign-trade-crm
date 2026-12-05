package com.codecodify.crm.core.modules.system.currency.application.dto;

import java.math.BigDecimal;

/**
 * 一条固定汇率的只读视图。
 *
 * @param currency 币种（ISO 4217 代码）
 * @param rate     1 单位该币种可兑换的主币种金额
 */
public record ExchangeRateView(String currency, BigDecimal rate) {
}
