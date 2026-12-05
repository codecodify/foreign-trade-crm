package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * 商机漏斗卡片。
 *
 * @param winRate 赢单率（百分数）= 赢单数 ÷（赢单数 + 输单数）；赢单与输单都为 0 时为空
 */
public record OpportunityFunnelView(
        List<StageFunnelItemView> stages,
        long wonCount,
        long lostCount,
        BigDecimal winRate) {

    public OpportunityFunnelView {
        stages = stages == null ? List.of() : List.copyOf(stages);
    }
}
