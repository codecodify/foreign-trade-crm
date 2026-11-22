package com.codecodify.crm.core.modules.activity.task.application.dto;

import java.time.Instant;

/**
 * 待办任务只读视图。
 */
public record ActivityTaskView(
        long id,
        String title,
        String content,
        String taskType,
        int priority,
        int status,
        Instant dueTime,
        Instant completedTime,
        String bizType,
        Long bizId,
        Long customerId,
        String customerName,
        Long contactId,
        String contactName,
        Long sourceFollowUpId,
        long assigneeUserId,
        String assigneeUserName,
        Long deptId,
        Instant createTime) {

    public ActivityTaskView withEnrichment(
            String customerDisplayName,
            String contactDisplayName,
            String assigneeDisplayName) {
        return new ActivityTaskView(
                id,
                title,
                content,
                taskType,
                priority,
                status,
                dueTime,
                completedTime,
                bizType,
                bizId,
                customerId,
                customerDisplayName,
                contactId,
                contactDisplayName,
                sourceFollowUpId,
                assigneeUserId,
                assigneeDisplayName,
                deptId,
                createTime);
    }
}
