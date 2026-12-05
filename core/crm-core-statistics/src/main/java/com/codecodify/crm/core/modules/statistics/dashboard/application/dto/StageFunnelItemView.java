package com.codecodify.crm.core.modules.statistics.dashboard.application.dto;

import java.math.BigDecimal;

/**
 * 商机漏斗的一行：同一阶段、同一币种的进行中商机汇总（金额按该币种计，不折算）。
 */
public record StageFunnelItemView(
        String stage,
        String currency,
        long opportunityCount,
        BigDecimal expectedAmount,
        BigDecimal weightedAmount) {
}
