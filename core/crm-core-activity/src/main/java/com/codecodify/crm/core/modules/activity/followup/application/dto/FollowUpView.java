package com.codecodify.crm.core.modules.activity.followup.application.dto;

import java.time.Instant;

/**
 * 跟进记录只读视图。
 */
public record FollowUpView(
        long id,
        String bizType,
        long bizId,
        Long customerId,
        Long contactId,
        String contactName,
        String followUpWay,
        String content,
        Instant followUpTime,
        Instant nextContactTime,
        long ownerUserId,
        String ownerUserName,
        Long deptId,
        Instant createTime) {

    public FollowUpView withEnrichment(String contactDisplayName, String ownerDisplayName) {
        return new FollowUpView(
                id,
                bizType,
                bizId,
                customerId,
                contactId,
                contactDisplayName,
                followUpWay,
                content,
                followUpTime,
                nextContactTime,
                ownerUserId,
                ownerDisplayName,
                deptId,
                createTime);
    }
}
