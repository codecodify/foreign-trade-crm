package com.codecodify.crm.core.modules.activity.task.application;

import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import com.codecodify.crm.core.modules.customer.api.CustomerReferenceDeleteGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 跟进记录与待办任务对客户删除的保护（包内可见）：客户名下仍有未删除的跟进记录或待办任务时阻止删除客户。
 * <p>这里直接依赖两个仓储而不经过应用服务：应用服务经权限守卫依赖 {@code CustomerApi}，
 * 而 {@code CustomerApiImpl} 又依赖收集本保护的客户应用服务，经由应用服务会形成构造器循环依赖。
 */
@Component
@RequiredArgsConstructor
class ActivityCustomerReferenceDeleteGuard implements CustomerReferenceDeleteGuard {

    private final ActivityTaskRepository taskRepository;
    private final FollowUpRepository followUpRepository;

    @Override
    public boolean hasActiveReferenceForUpdate(long customerId) {
        return taskRepository.existsActiveByCustomerIdForUpdate(customerId)
                || followUpRepository.existsActiveByCustomerIdForUpdate(customerId);
    }
}
