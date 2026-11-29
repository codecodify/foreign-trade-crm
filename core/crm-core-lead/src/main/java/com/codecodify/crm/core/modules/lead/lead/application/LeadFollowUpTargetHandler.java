package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.activity.api.FollowUpBizTargetHandler;
import com.codecodify.crm.core.modules.lead.LeadErrorCodes;
import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;
import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.audit.LeadAuditOperatorResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;

/**
 * 线索跟进目标处理器（包内可见）：
 * 当跟进模块（{@code activity}）对 {@code bizType = "lead"} 新增跟进记录时，
 * 同事务加锁校验线索存在且当前用户具备写权限，自动将线索由“未跟进”推进至“跟进中”，
 * 并更新 {@code contact_last_time} 与 {@code contact_next_time}。
 */
@Component
@RequiredArgsConstructor
class LeadFollowUpTargetHandler implements FollowUpBizTargetHandler {

    private static final String PERM_LEAD_UPDATE = "lead:lead:update";

    private final LeadRepository leadRepository;
    private final LeadAccessAuthorizer accessAuthorizer;
    private final LeadAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return LeadAccessAuthorizer.BIZ_TYPE_LEAD;
    }

    @Override
    public String validateAndRecordFollowUp(long bizId, Instant followUpTime, Instant nextContactTime) {
        Lead lead = leadRepository.lockById(bizId)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
        accessAuthorizer.checkWritable(lead, PERM_LEAD_UPDATE);
        lead.recordFollowUp(followUpTime, nextContactTime);
        if (!lead.changes().isEmpty()) {
            leadRepository.update(lead, operatorResolver.resolve(), clock.instant());
        }
        return lead.name();
    }

    @Override
    public void lockAndValidateTargetWritable(long bizId) {
        Lead lead = leadRepository.lockById(bizId)
                .orElseThrow(() -> new BusinessException(LeadErrorCodes.LEAD_NOT_FOUND));
        accessAuthorizer.checkWritable(lead, PERM_LEAD_UPDATE);
    }
}
