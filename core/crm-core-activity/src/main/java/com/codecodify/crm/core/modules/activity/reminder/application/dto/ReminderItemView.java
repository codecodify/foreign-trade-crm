package com.codecodify.crm.core.modules.activity.reminder.application.dto;

import java.time.Instant;

/**
 * 提醒中心单条提醒明细只读视图。
 */
public record ReminderItemView(
        String reminderType,
        String bizType,
        long bizId,
        Long customerId,
        String title,
        String subtitle,
        Instant referenceTime) {
}
