package com.codecodify.crm.core.modules.activity.task.adapter.web.request;

import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageQuery;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskSceneType;

/**
 * 待办任务分页查询请求参数。
 */
public record ActivityTaskPageRequest(
        Integer pageNo,
        Integer pageSize,
        String sceneType,
        Integer status,
        Integer priority,
        String taskType,
        String customerId,
        String assigneeUserId,
        String keyword) {

    public ActivityTaskPageQuery toQuery() {
        return new ActivityTaskPageQuery(
                pageNo == null ? ActivityTaskPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? ActivityTaskPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                ActivityTaskSceneType.fromCodeOrDefault(sceneType),
                status,
                priority,
                taskType,
                ActivityHttpIds.parseOptionalPositive(customerId, "customerId"),
                ActivityHttpIds.parseOptionalPositive(assigneeUserId, "assigneeUserId"),
                keyword);
    }
}
