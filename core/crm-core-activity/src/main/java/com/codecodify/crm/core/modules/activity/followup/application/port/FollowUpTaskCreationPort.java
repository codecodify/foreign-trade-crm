package com.codecodify.crm.core.modules.activity.followup.application.port;

import java.time.Instant;

/**
 * 写跟进时派生下次联系待办任务的协作端口：
 * 由 task 子域实现，使 followup 与 task 两个子域的 ApplicationService 解耦。
 */
public interface FollowUpTaskCreationPort {

    /**
     * 在跟进事务内派生一条下次联系待办任务。
     */
    long createNextFollowUpTask(
            long sourceFollowUpId,
            String bizType,
            long bizId,
            Long customerId,
            Long contactId,
            String title,
            String content,
            Instant dueTime,
            long assigneeUserId,
            Long deptId);

    /** 在当前写事务中加锁检查指定业务对象（bizType + bizId）名下是否存在未删除的待办任务。 */
    default boolean existsActiveTaskByBizForUpdate(String bizType, long bizId) {
        return false;
    }
}
