package com.codecodify.crm.core.modules.activity.reminder.adapter.web.response;

import java.util.List;

/**
 * 提醒中心分页查询响应。
 */
public record ReminderPageResponse(
        long total,
        List<ReminderItemResponse> list) {

    public ReminderPageResponse {
        list = List.copyOf(list);
    }
}
