package com.codecodify.crm.core.modules.opportunity.domain;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityForecast;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItem;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityItems;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityStage;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * {@link Opportunity}、{@link OpportunityForecast} 与 {@link OpportunityItems} 领域模型单元测试。
 */
class OpportunityDomainTest {

    @Test
    void opportunityEnforcesStageWinRateWeightedAmountEndStateLockAndLoseReason() {
        Instant now = Instant.parse("2026-11-29T09:00:00Z");
        OpportunityItems items = OpportunityItems.of(List.of(
                OpportunityItem.of(1001L, "SP-550W", "550W 组件", "PCS", 100, new BigDecimal("65.00"), null),
                OpportunityItem.of(1002L, "INV-10KW", "10kW 逆变器", "SET", 10, new BigDecimal("350.00"), null)));
        assertThat(items.totalAmount()).isEqualByComparingTo("10000.0000");

        // 同一商机下产品重复 -> 抛 OPPORTUNITY_ITEM_DUPLICATE_PRODUCT
        assertThatThrownBy(() -> OpportunityItems.of(List.of(
                OpportunityItem.of(1001L, "SP-550W", "550W 组件", "PCS", 100, new BigDecimal("65.00"), null),
                OpportunityItem.of(1001L, "SP-550W", "550W 组件", "PCS", 50, new BigDecimal("68.00"), null))))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(OpportunityErrorCodes.OPPORTUNITY_ITEM_DUPLICATE_PRODUCT.code());

        OpportunityForecast forecast = new OpportunityForecast(
                "usd", items.totalAmount(), OpportunityStage.REQUIREMENT_CONFIRM.defaultWinRate(),
                LocalDate.of(2026, 12, 31));
        assertThat(forecast.currency()).isEqualTo("USD");
        assertThat(forecast.winRate()).isEqualTo(10);
        assertThat(forecast.weightedAmount()).isEqualByComparingTo("1000.0000");

        Opportunity opp = Opportunity.create(
                "德国慕尼黑 100kW 工商业光伏项目",
                500L,
                600L,
                OpportunityStage.REQUIREMENT_CONFIRM,
                forecast,
                null,
                10L,
                100L,
                now,
                "年度重点商机");

        // 提交与当前相同的阶段报错 OPPORTUNITY_STAGE_UNCHANGED
        assertThatThrownBy(() -> opp.advanceStage(
                OpportunityStage.REQUIREMENT_CONFIRM, null, null, now.plusSeconds(60)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(OpportunityErrorCodes.OPPORTUNITY_STAGE_UNCHANGED.code());

        // 推进至已报价（QUOTED -> 默认赢率 30%，加权金额 3000.0000）
        opp.advanceStage(OpportunityStage.QUOTED, null, null, now.plusSeconds(120));
        assertThat(opp.stage()).isEqualTo(OpportunityStage.QUOTED);
        assertThat(opp.winRate()).isEqualTo(30);
        assertThat(opp.weightedAmount()).isEqualByComparingTo("3000.0000");

        // 输单必须提供原因（OPPORTUNITY_LOSE_REASON_REQUIRED）
        assertThatThrownBy(() -> opp.advanceStage(
                OpportunityStage.LOST, null, "  ", now.plusSeconds(180)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(OpportunityErrorCodes.OPPORTUNITY_LOSE_REASON_REQUIRED.code());

        opp.advanceStage(OpportunityStage.LOST, null, "客户倾向本地现货供应商，交期不匹配", now.plusSeconds(180));
        assertThat(opp.stage()).isEqualTo(OpportunityStage.LOST);
        assertThat(opp.winRate()).isZero();
        assertThat(opp.weightedAmount()).isEqualByComparingTo("0.0000");
        assertThat(opp.closeTime()).isEqualTo(now.plusSeconds(180));

        // 结束后不能再推进阶段（OPPORTUNITY_END_STAGE_IMMUTABLE）
        assertThatThrownBy(() -> opp.advanceStage(
                OpportunityStage.NEGOTIATION, null, null, now.plusSeconds(240)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode().code())
                .isEqualTo(OpportunityErrorCodes.OPPORTUNITY_END_STAGE_IMMUTABLE.code());

        // 主管重新打开输单商机 -> 恢复至需求确认（10% 赢率）
        opp.reopen(now.plusSeconds(300));
        assertThat(opp.stage()).isEqualTo(OpportunityStage.REQUIREMENT_CONFIRM);
        assertThat(opp.winRate()).isEqualTo(10);
        assertThat(opp.loseReason()).isNull();
        assertThat(opp.closeTime()).isNull();
    }
}
