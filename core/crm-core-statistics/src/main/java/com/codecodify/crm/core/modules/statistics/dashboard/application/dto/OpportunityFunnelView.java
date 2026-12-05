package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商机漏斗卡片。
 *
 * @param winRate                   赢单率（百分数）= 赢单数 ÷（赢单数 + 输单数）；赢单与输单都为 0 时为空
 * @param mainCurrencyExpectedAmount 进行中商机预计金额折算到主币种的合计，只累计已折算的行
 * @param mainCurrencyWeightedAmount 进行中商机加权预测金额折算到主币种的合计，只累计已折算的行
 * @param unconvertedCurrencies      出现了但没有固定汇率、因而未计入合计的币种，按字典序排列
 */
public record OpportunityFunnelView(
        List<StageFunnelItemView> stages,
        long wonCount,
        long lostCount,
        BigDecimal winRate,
        BigDecimal mainCurrencyExpectedAmount,
        BigDecimal mainCurrencyWeightedAmount,
        List<String> unconvertedCurrencies) {

    public OpportunityFunnelView {
        stages = stages == null ? List.of() : List.copyOf(stages);
        unconvertedCurrencies = unconvertedCurrencies == null ? List.of() : List.copyOf(unconvertedCurrencies);
    }
}
