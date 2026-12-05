package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 商机漏斗的一行：同一阶段、同一币种的进行中商机汇总。
 *
 * @param exchangeRate               折算到主币种所用固定汇率（1 单位该币种可兑换的主币种金额）；未维护或主币种未设置时为空
 * @param mainCurrencyExpectedAmount 折算到主币种的预计金额；未折算时为空
 * @param mainCurrencyWeightedAmount 折算到主币种的加权预测金额；未折算时为空
 */
public record StageFunnelItemView(
        String stage,
        String currency,
        long opportunityCount,
        BigDecimal expectedAmount,
        BigDecimal weightedAmount,
        BigDecimal exchangeRate,
        BigDecimal mainCurrencyExpectedAmount,
        BigDecimal mainCurrencyWeightedAmount) {
}
