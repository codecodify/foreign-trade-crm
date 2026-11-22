package com.codecodify.crm.core.modules.activity.task.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 待办任务分页查询条件。
 */
public record ActivityTaskPageQuery(
        int pageNo,
        int pageSize,
        ActivityTaskSceneType sceneType,
        Integer status,
        Integer priority,
        String taskType,
        Long customerId,
        Long assigneeUserId,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public ActivityTaskPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 最小为 1");
        }
        pageSize = PageSize.normalize(pageSize);
        sceneType = sceneType == null ? ActivityTaskSceneType.ALL : sceneType;
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (assigneeUserId != null && assigneeUserId <= 0L) {
            throw new InvalidParameterException("assigneeUserId 必须大于 0");
        }
    }

    public static ActivityTaskPageQuery defaultQuery() {
        return new ActivityTaskPageQuery(
                DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, ActivityTaskSceneType.ALL,
                null, null, null, null, null, null);
    }
}
