package com.codecodify.crm.core.modules.activity.task.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 新建销售待办任务命令。
 */
public record ActivityTaskCreateCommand(
        String title,
        String content,
        String taskType,
        Integer priority,
        Instant dueTime,
        String bizType,
        Long bizId,
        Long customerId,
        Long contactId,
        Long assigneeUserId) {

    public ActivityTaskCreateCommand {
        if (title == null || title.isBlank() || title.trim().length() > 128) {
            throw new InvalidParameterException("title 长度需在 1..128 之间");
        }
        if (content != null && content.trim().length() > 1_000) {
            throw new InvalidParameterException("content 长度不能超过 1000 个字符");
        }
        if (dueTime == null) {
            throw new InvalidParameterException("dueTime 不能为空");
        }
        if (bizId != null && bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        if (assigneeUserId != null && assigneeUserId <= 0L) {
            throw new InvalidParameterException("assigneeUserId 必须大于 0");
        }
    }
}
