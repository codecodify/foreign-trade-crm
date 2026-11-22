package com.codecodify.crm.core.modules.activity.followup.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 新增销售跟进记录命令。
 */
public record FollowUpCreateCommand(
        String bizType,
        long bizId,
        Long customerId,
        Long contactId,
        String followUpWay,
        String content,
        Instant followUpTime,
        Instant nextContactTime,
        boolean createNextTask,
        String nextTaskTitle) {

    public FollowUpCreateCommand {
        if (bizType == null || bizType.isBlank()) {
            throw new InvalidParameterException("bizType 不能为空");
        }
        if (bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
        if (followUpWay == null || followUpWay.isBlank()) {
            throw new InvalidParameterException("followUpWay 不能为空");
        }
        if (content == null || content.isBlank() || content.trim().length() > 2_000) {
            throw new InvalidParameterException("content 长度需在 1..2000 之间");
        }
        if (nextTaskTitle != null) {
            nextTaskTitle = nextTaskTitle.trim();
            if (nextTaskTitle.isEmpty()) {
                nextTaskTitle = null;
            } else if (nextTaskTitle.length() > 128) {
                throw new InvalidParameterException("nextTaskTitle 长度不能超过 128 个字符");
            }
        }
    }
}
