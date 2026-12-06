package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.inquiry.inbox.domain.repository.InquiryRepository;
import com.codecodify.crm.core.modules.inquiry.support.audit.InquiryAuditOperatorResolver;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 员工离职交接时的外贸询盘参与者（包内可见）：
 * 盘点并移交离职员工名下已分配/已回复但尚未转化关闭的进行中询盘。
 */
@Component
@RequiredArgsConstructor
class InquiryUserOffboardingParticipant implements UserOffboardingHandoverParticipant {

    private final InquiryRepository inquiryRepository;
    private final InquiryAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return "inquiry";
    }

    @Override
    public String displayName() {
        return "进行中询盘";
    }

    @Override
    public long countPendingAssets(long fromUserId) {
        return inquiryRepository.countActiveByOwner(fromUserId);
    }

    @Override
    public UserOffboardingHandoverResult handover(UserOffboardingHandoverRequest request) {
        int transferred = inquiryRepository.reassignActiveByOwner(
                request.fromUserId(),
                request.targetUserId(),
                request.targetDeptId(),
                operatorResolver.resolve(),
                clock.instant());
        return new UserOffboardingHandoverResult(bizType(), displayName(), transferred);
    }
}
