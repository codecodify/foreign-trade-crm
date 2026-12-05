package com.codecodify.crm.core.modules.system.api.currency;

import java.math.BigDecimal;

/**
 * 一条固定汇率。
 *
 * @param currency 币种（ISO 4217 代码）
 * @param rate     1 单位该币种可兑换的主币种金额，保留 6 位小数
 */
public record ExchangeRateDto(String currency, BigDecimal rate) {
}
