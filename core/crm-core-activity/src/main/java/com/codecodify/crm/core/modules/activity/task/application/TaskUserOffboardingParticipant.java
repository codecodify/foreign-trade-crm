package com.codecodify.crm.core.modules.activity.task.application;

import com.codecodify.crm.core.modules.activity.support.audit.ActivityAuditOperatorResolver;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverParticipant;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverRequest;
import com.codecodify.crm.core.modules.system.api.handover.UserOffboardingHandoverResult;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.Clock;

/**
 * 员工离职交接时的销售待办任务参与者（包内可见）：
 * 盘点并移交离职员工名下尚未完成的全部待办任务（包括线索任务、询盘任务与剩余客户任务）。
 */
@Component
@RequiredArgsConstructor
class TaskUserOffboardingParticipant implements UserOffboardingHandoverParticipant {

    private final ActivityTaskRepository taskRepository;
    private final ActivityAuditOperatorResolver operatorResolver;
    private final Clock clock;

    @Override
    public String bizType() {
        return "activity_task";
    }

    @Override
    public String displayName() {
        return "待处理任务";
    }

    @Override
    public long countPendingAssets(long fromUserId) {
        return taskRepository.countPendingByAssignee(fromUserId);
    }

    @Override
    public UserOffboardingHandoverResult handover(UserOffboardingHandoverRequest request) {
        int transferred = taskRepository.reassignPendingByAssignee(
                request.fromUserId(),
                request.targetUserId(),
                request.targetDeptId(),
                operatorResolver.resolve(),
                clock.instant());
        return new UserOffboardingHandoverResult(bizType(), displayName(), transferred);
    }
}
