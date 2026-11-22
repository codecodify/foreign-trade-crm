package com.codecodify.crm.core.modules.activity.task.adapter.handover;

import com.codecodify.crm.core.modules.activity.task.application.ActivityTaskApplicationService;
import com.codecodify.crm.core.modules.customer.api.CustomerHandoverParticipant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 客户转移与合并时的 Activity 下游同步适配器：
 * 实现 {@link CustomerHandoverParticipant}（bizType = "activity"），
 * 在客户转移勾选 "activity" 时同事务将未完成待办任务移交新负责人，
 * 在客户合并时同事务将源客户名下的跟进记录与待办任务归并至保留主客户。
 */
@Component
@RequiredArgsConstructor
public class ActivityCustomerHandoverAdapter implements CustomerHandoverParticipant {

    public static final String BIZ_TYPE_ACTIVITY = "activity";

    private final ActivityTaskApplicationService taskService;

    @Override
    public String bizType() {
        return BIZ_TYPE_ACTIVITY;
    }

    @Override
    public void onCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        taskService.handleCustomerTransferred(customerId, fromUserId, toUserId, toDeptId);
    }

    @Override
    public void onCustomerMerged(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId) {
        taskService.handleCustomerMerged(sourceCustomerId, targetCustomerId);
    }
}
