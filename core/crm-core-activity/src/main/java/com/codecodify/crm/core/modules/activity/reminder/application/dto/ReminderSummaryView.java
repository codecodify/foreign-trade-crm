package com.codecodify.crm.core.modules.activity.reminder.application.dto;

import java.util.Map;

/**
 * 提醒中心角标数量汇总视图。
 *
 * @param totalCount    全部待处理提醒总数
 * @param countsByType  按提醒类型编码（如 TODAY_TASK、OVERDUE_TASK 等）分组的待处理数量
 */
public record ReminderSummaryView(
        long totalCount,
        Map<String, Long> countsByType) {

    public ReminderSummaryView {
        countsByType = countsByType == null ? Map.of() : Map.copyOf(countsByType);
    }
}
