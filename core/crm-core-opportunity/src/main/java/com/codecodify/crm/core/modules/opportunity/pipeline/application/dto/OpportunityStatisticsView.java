package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 看板商机统计只读视图：当前进行中商机的阶段漏斗，以及指定时间区间内结束的赢单与输单数量，
 * 只含当前用户数据范围内的商机。
 */
public record OpportunityStatisticsView(List<StageAmount> funnel, long wonCount, long lostCount) {

    public OpportunityStatisticsView {
        funnel = funnel == null ? List.of() : List.copyOf(funnel);
    }

    /** 漏斗的一行：同一阶段、同一币种的商机汇总（金额按该币种计，不折算）。 */
    public record StageAmount(
            String stage,
            String currency,
            long opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount) {
    }
}
