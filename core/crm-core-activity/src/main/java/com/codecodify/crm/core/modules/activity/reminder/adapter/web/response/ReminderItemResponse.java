package com.codecodify.crm.core.modules.activity.reminder.adapter.web.response;

import com.codecodify.crm.core.modules.activity.reminder.application.dto.ReminderItemView;
import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;

import java.time.Instant;

/**
 * 提醒中心单条提醒明细响应 DTO。
 */
public record ReminderItemResponse(
        String reminderType,
        String bizType,
        String bizId,
        String customerId,
        String title,
        String subtitle,
        Instant referenceTime) {

    public static ReminderItemResponse from(ReminderItemView view) {
        return new ReminderItemResponse(
                view.reminderType(),
                view.bizType(),
                Long.toString(view.bizId()),
                ActivityHttpIds.format(view.customerId()),
                view.title(),
                view.subtitle(),
                view.referenceTime());
    }
}
