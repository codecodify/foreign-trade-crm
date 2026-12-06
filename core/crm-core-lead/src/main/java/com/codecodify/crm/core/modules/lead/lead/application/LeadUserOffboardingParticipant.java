package com.codecodify.crm.core.modules.lead.lead.application;

import com.codecodify.crm.core.modules.lead.lead.domain.repository.LeadRepository;
import com.codecodify.crm.core.modules.lead.support.audit.LeadAuditOperatorResolver;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 员工离职交接时的外贸线索参与者（包内可见）：
 * 盘点并移交离职员工名下处于未跟进/跟进中的全部活跃线索。
 */
@Component
@RequiredArgsConstructor
class LeadUserOffboardingParticipant implements UserOffboardingHandoverParticipant {

    private final LeadRepository leadRepository;
    private final LeadAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return "lead";
    }

    @Override
    public String displayName() {
        return "跟进中线索";
    }

    @Override
    public long countPendingAssets(long fromUserId) {
        return leadRepository.countActiveByOwner(fromUserId);
    }

    @Override
    public UserOffboardingHandoverResult handover(UserOffboardingHandoverRequest request) {
        int transferred = leadRepository.reassignActiveByOwner(
                request.fromUserId(),
                request.targetUserId(),
                request.targetDeptId(),
                operatorResolver.resolve(),
                clock.instant());
        return new UserOffboardingHandoverResult(bizType(), displayName(), transferred);
    }
}
