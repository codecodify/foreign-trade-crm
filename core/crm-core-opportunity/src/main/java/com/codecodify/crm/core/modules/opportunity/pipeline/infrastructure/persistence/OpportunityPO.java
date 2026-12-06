package com.codecodify.crm.core.modules.opportunity.pipeline.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityForecast;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.OpportunityStage;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * 外贸商机持久化对象，对应 {@code crm_opportunity} 表。
 * 负责与领域对象 {@link Opportunity} 及只读视图 {@link OpportunityView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_opportunity")
public class OpportunityPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String name;

    private Long customerId;

    private Long contactId;

    private String stage;

    private Integer winRate;

    private String currency;

    private BigDecimal expectedAmount;

    private LocalDate expectedCloseDate;

    private String loseReason;

    private Instant closeTime;

    private Long ownerUserId;

    private Long deptId;

    private Instant lastActivityTime;

    private String remark;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static OpportunityPO fromNew(Opportunity opportunity, long operator, Instant now) {
        var po = new OpportunityPO();
        po.setName(opportunity.name());
        po.setCustomerId(opportunity.customerId());
        po.setContactId(opportunity.contactId());
        po.setStage(opportunity.stage().name());
        po.setWinRate(opportunity.winRate());
        po.setCurrency(opportunity.currency());
        po.setExpectedAmount(opportunity.expectedAmount());
        po.setExpectedCloseDate(opportunity.expectedCloseDate());
        po.setLoseReason(opportunity.loseReason());
        po.setCloseTime(opportunity.closeTime());
        po.setOwnerUserId(opportunity.ownerUserId());
        po.setDeptId(opportunity.deptId());
        po.setLastActivityTime(opportunity.lastActivityTime());
        po.setRemark(opportunity.remark());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    Opportunity toDomain() {
        OpportunityStage parsedStage = OpportunityStage.fromCodeOrDefault(stage);
        int effectiveWinRate = winRate == null ? parsedStage.defaultWinRate() : winRate;
        OpportunityForecast forecast = new OpportunityForecast(
                currency,
                expectedAmount,
                effectiveWinRate,
                expectedCloseDate);
        return Opportunity.restore(
                id,
                name,
                customerId,
                contactId,
                parsedStage,
                forecast,
                loseReason,
                closeTime,
                ownerUserId,
                deptId,
                lastActivityTime == null ? createTime : lastActivityTime,
                remark);
    }

    OpportunityView toView() {
        OpportunityStage parsedStage = OpportunityStage.fromCodeOrDefault(stage);
        int effectiveWinRate = winRate == null ? parsedStage.defaultWinRate() : winRate;
        OpportunityForecast forecast = new OpportunityForecast(
                currency,
                expectedAmount,
                effectiveWinRate,
                expectedCloseDate);
        return new OpportunityView(
                id,
                name,
                customerId,
                null,
                contactId,
                null,
                parsedStage.name(),
                forecast.winRate(),
                forecast.currency(),
                forecast.expectedAmount(),
                forecast.weightedAmount(),
                expectedCloseDate,
                loseReason,
                closeTime,
                ownerUserId,
                null,
                deptId,
                lastActivityTime,
                remark,
                List.of(),
                createTime);
    }
}
