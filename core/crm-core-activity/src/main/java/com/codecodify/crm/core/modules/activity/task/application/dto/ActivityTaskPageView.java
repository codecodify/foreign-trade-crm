package com.codecodify.crm.core.modules.activity.task.application.dto;

import java.util.List;

/**
 * 待办任务分页只读视图。
 */
public record ActivityTaskPageView(long total, List<ActivityTaskView> items) {

    public ActivityTaskPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
