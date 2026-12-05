package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OpportunityFunnelView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.StageFunnelItemView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商机漏斗卡片。
 *
 * @param mainCurrencyExpectedAmount 进行中商机预计金额折算到主币种的合计，只累计已折算的行
 * @param mainCurrencyWeightedAmount 加权预测金额折算到主币种的合计，只累计已折算的行
 * @param unconvertedCurrencies      出现了但没有固定汇率、因而未计入合计的币种
 */
public record OpportunityFunnelResponse(
        List<Stage> stages,
        long wonCount,
        long lostCount,
        BigDecimal winRate,
        BigDecimal mainCurrencyExpectedAmount,
        BigDecimal mainCurrencyWeightedAmount,
        List<String> unconvertedCurrencies) {

    public OpportunityFunnelResponse {
        stages = stages == null ? List.of() : List.copyOf(stages);
        unconvertedCurrencies = unconvertedCurrencies == null ? List.of() : List.copyOf(unconvertedCurrencies);
    }

    public static OpportunityFunnelResponse from(OpportunityFunnelView view) {
        return new OpportunityFunnelResponse(
                view.stages().stream().map(Stage::from).toList(),
                view.wonCount(),
                view.lostCount(),
                view.winRate(),
                view.mainCurrencyExpectedAmount(),
                view.mainCurrencyWeightedAmount(),
                view.unconvertedCurrencies());
    }

    /**
     * 漏斗的一行：同一阶段、同一币种的进行中商机汇总。
     *
     * @param exchangeRate               折算到主币种所用固定汇率；未维护或主币种未设置时为空
     * @param mainCurrencyExpectedAmount 折算到主币种的预计金额；未折算时为空
     * @param mainCurrencyWeightedAmount 折算到主币种的加权预测金额；未折算时为空
     */
    public record Stage(
            String stage,
            String currency,
            long opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount,
            BigDecimal exchangeRate,
            BigDecimal mainCurrencyExpectedAmount,
            BigDecimal mainCurrencyWeightedAmount) {

        public static Stage from(StageFunnelItemView view) {
            return new Stage(
                    view.stage(),
                    view.currency(),
                    view.opportunityCount(),
                    view.expectedAmount(),
                    view.weightedAmount(),
                    view.exchangeRate(),
                    view.mainCurrencyExpectedAmount(),
                    view.mainCurrencyWeightedAmount());
        }
    }
}
