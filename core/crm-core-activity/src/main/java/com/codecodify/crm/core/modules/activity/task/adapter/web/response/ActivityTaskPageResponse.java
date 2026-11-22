package com.codecodify.crm.core.modules.activity.task.adapter.web.response;

import java.util.List;

/**
 * 待办任务分页查询响应。
 */
public record ActivityTaskPageResponse(long total, List<ActivityTaskResponse> list) {

    public ActivityTaskPageResponse {
        list = List.copyOf(list);
    }
}
