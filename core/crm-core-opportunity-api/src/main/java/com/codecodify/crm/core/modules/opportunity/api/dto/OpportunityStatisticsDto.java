package com.codecodify.crm.core.modules.opportunity.api.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 供看板使用的商机统计 DTO：当前进行中商机的阶段漏斗，以及指定时间区间 [startTime, endTime) 内结束的赢单与输单数量。
 * 只包含当前登录用户数据范围内的商机。
 *
 * @param funnel    进行中商机按阶段与币种的汇总（阶段为 REQUIREMENT_CONFIRM、QUOTED、SAMPLING、NEGOTIATION 之一）
 * @param wonCount  区间内结束的赢单商机数
 * @param lostCount 区间内结束的输单商机数（不计无效）
 */
public record OpportunityStatisticsDto(List<StageFunnel> funnel, long wonCount, long lostCount) {

    public OpportunityStatisticsDto {
        funnel = funnel == null ? List.of() : List.copyOf(funnel);
    }

    /**
     * 漏斗的一行：同一阶段、同一币种的商机汇总。
     *
     * @param expectedAmount  预计成单金额合计（按该币种）
     * @param weightedAmount  加权预测金额合计（预计金额 × 赢率，按该币种，不折算）
     */
    public record StageFunnel(
            String stage,
            String currency,
            long opportunityCount,
            BigDecimal expectedAmount,
            BigDecimal weightedAmount) {
    }
}
