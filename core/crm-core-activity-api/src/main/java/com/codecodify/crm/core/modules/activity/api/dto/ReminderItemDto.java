package com.codecodify.crm.core.modules.activity.api.dto;

import java.time.Instant;

/**
 * 统一提醒明细条目 DTO。
 *
 * @param reminderType 提醒类型
 * @param bizType      关联业务类型（如 activity_task / customer / inquiry / opportunity）
 * @param bizId        关联业务记录 ID
 * @param customerId   关联客户 ID（可为 null）
 * @param title        主标题（如任务标题或客户名称）
 * @param subtitle     副标题或提示说明
 * @param referenceTime 关联截止时刻、下次联系时刻或分配时刻（UTC）
 */
public record ReminderItemDto(
        ReminderType reminderType,
        String bizType,
        long bizId,
        Long customerId,
        String title,
        String subtitle,
        Instant referenceTime) {
}
