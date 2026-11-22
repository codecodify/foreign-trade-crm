package com.codecodify.crm.core.modules.activity.task.adapter.web.response;

import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;

import java.time.Instant;

/**
 * 待办任务响应 DTO。
 */
public record ActivityTaskResponse(
        String id,
        String title,
        String content,
        String taskType,
        int priority,
        int status,
        Instant dueTime,
        Instant completedTime,
        String bizType,
        String bizId,
        String customerId,
        String customerName,
        String contactId,
        String contactName,
        String sourceFollowUpId,
        String assigneeUserId,
        String assigneeUserName,
        String deptId,
        Instant createTime) {

    public static ActivityTaskResponse from(ActivityTaskView view) {
        return new ActivityTaskResponse(
                Long.toString(view.id()),
                view.title(),
                view.content(),
                view.taskType(),
                view.priority(),
                view.status(),
                view.dueTime(),
                view.completedTime(),
                view.bizType(),
                ActivityHttpIds.format(view.bizId()),
                ActivityHttpIds.format(view.customerId()),
                view.customerName(),
                ActivityHttpIds.format(view.contactId()),
                view.contactName(),
                ActivityHttpIds.format(view.sourceFollowUpId()),
                Long.toString(view.assigneeUserId()),
                view.assigneeUserName(),
                ActivityHttpIds.format(view.deptId()),
                view.createTime());
    }
}
