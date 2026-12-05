package com.codecodify.crm.core.modules.statistics.dashboard.adapter.web.response;

import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.OpportunityFunnelView;
import com.codecodify.crm.core.modules.statistics.dashboard.application.dto.StageFunnelItemView;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商机漏斗卡片。
 */
public record OpportunityFunnelResponse(List<Stage> stages, long wonCount, long lostCount, BigDecimal winRate) {

    public OpportunityFunnelResponse {
        stages = stages == null ? List.of() : List.copyOf(stages);
    }

    public static OpportunityFunnelResponse from(OpportunityFunnelView view) {
        return new OpportunityFunnelResponse(
                view.stages().stream().map(Stage::from).toList(),
                view.wonCount(),
                view.lostCount(),
                view.winRate());
    }

    /** 漏斗的一行：同一阶段、同一币种的进行中商机汇总。 */
    public record Stage(
            String stage,
            String currency,
            long opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount) {

        public static Stage from(StageFunnelItemView view) {
            return new Stage(
                    view.stage(), view.currency(), view.opportunityCount(),
                    view.expectedAmount(), view.weightedAmount());
        }
    }
}
