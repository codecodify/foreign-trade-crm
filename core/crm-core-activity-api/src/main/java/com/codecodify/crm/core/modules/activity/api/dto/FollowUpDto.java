package com.codecodify.crm.core.modules.activity.api.dto;

import java.time.Instant;

/**
 * 跨模块跟进记录只读 DTO。
 */
public record FollowUpDto(
        long id,
        String bizType,
        long bizId,
        Long customerId,
        Long contactId,
        String followUpWay,
        String content,
        Instant followUpTime,
        Instant nextContactTime,
        long ownerUserId,
        Long deptId,
        Instant createTime) {
}
