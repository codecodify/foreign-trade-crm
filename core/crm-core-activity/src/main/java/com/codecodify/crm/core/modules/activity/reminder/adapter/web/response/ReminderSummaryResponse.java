package com.codecodify.crm.core.modules.activity.reminder.adapter.web.response;

import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderSummaryView;

import java.util.Map;

/**
 * 提醒中心角标汇总响应 DTO。
 */
public record ReminderSummaryResponse(
        long totalCount,
        Map<String, Long> countsByType) {

    public ReminderSummaryResponse {
        countsByType = countsByType == null ? Map.of() : Map.copyOf(countsByType);
    }

    public static ReminderSummaryResponse from(ReminderSummaryView view) {
        return new ReminderSummaryResponse(view.totalCount(), view.countsByType());
    }
}
