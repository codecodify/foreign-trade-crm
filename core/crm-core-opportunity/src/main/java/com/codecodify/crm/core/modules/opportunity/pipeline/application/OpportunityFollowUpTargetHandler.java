package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.activity.api.FollowUpBizTargetHandler;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.repository.OpportunityRepository;
import com.codecodify.crm.core.modules.opportunity.support.audit.OpportunityAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * 商机跟进目标处理器（包内可见）：
 * 当跟进模块（{@code activity}）对 {@code bizType = "opportunity"} 新增跟进记录时，
 * 同事务加锁校验商机存在且当前用户具备写权限，并刷新商机的 {@code last_activity_time}（重置停滞计时）。
 */
@Component
@RequiredArgsConstructor
class OpportunityFollowUpTargetHandler implements FollowUpBizTargetHandler {

    private static final String PERM_OPPORTUNITY_UPDATE = "opportunity:opportunity:update";

    private final OpportunityRepository opportunityRepository;
    private final OpportunityAccessAuthorizer accessAuthorizer;
    private final OpportunityAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return OpportunityAccessAuthorizer.BIZ_TYPE_OPPORTUNITY;
    }

    @Override
    public String validateAndRecordFollowUp(long bizId, Instant followUpTime, Instant nextContactTime) {
        Opportunity opportunity = opportunityRepository.lockById(bizId)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
        accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_UPDATE);
        opportunity.touchActivity(followUpTime);
        if (!opportunity.changes().isEmpty()) {
            opportunityRepository.update(opportunity, operatorResolver.resolve(), clock.instant());
        }
        return opportunity.name();
    }

    @Override
    public void lockAndValidateTargetWritable(long bizId) {
        Opportunity opportunity = opportunityRepository.lockById(bizId)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_NOT_FOUND));
        accessAuthorizer.checkWritable(opportunity, PERM_OPPORTUNITY_UPDATE);
    }
}
