package com.codecodify.crm.core.modules.activity.reminder.application.dto;

import java.util.List;

/**
 * 提醒中心分页只读视图。
 */
public record ReminderPageView(
        long total,
        List<ReminderItemView> items) {

    public ReminderPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
