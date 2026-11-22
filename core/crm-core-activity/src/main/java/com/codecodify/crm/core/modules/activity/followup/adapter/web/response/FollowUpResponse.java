package com.codecodify.crm.core.modules.activity.followup.adapter.web.response;

import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;
import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;

import java.time.Instant;

/**
 * 跟进记录响应 DTO。
 */
public record FollowUpResponse(
        String id,
        String bizType,
        String bizId,
        String customerId,
        String contactId,
        String contactName,
        String followUpWay,
        String content,
        Instant followUpTime,
        Instant nextContactTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        Instant createTime) {

    public static FollowUpResponse from(FollowUpView view) {
        return new FollowUpResponse(
                Long.toString(view.id()),
                view.bizType(),
                Long.toString(view.bizId()),
                ActivityHttpIds.format(view.customerId()),
                ActivityHttpIds.format(view.contactId()),
                view.contactName(),
                view.followUpWay(),
                view.content(),
                view.followUpTime(),
                view.nextContactTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                ActivityHttpIds.format(view.deptId()),
                view.createTime());
    }
}
