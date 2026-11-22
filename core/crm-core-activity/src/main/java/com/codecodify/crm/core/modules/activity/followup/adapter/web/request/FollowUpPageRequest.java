package com.codecodify.crm.core.modules.activity.followup.adapter.web.request;

import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageQuery;
import com.codecodify.crm.core.modules.activity.support.web.binding.ActivityHttpIds;

/**
 * 跟进记录分页查询请求参数。
 */
public record FollowUpPageRequest(
        Integer pageNo,
        Integer pageSize,
        String bizType,
        String bizId,
        String customerId,
        String contactId,
        String followUpWay,
        String keyword) {

    public FollowUpPageQuery toQuery() {
        return new FollowUpPageQuery(
                pageNo == null ? FollowUpPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? FollowUpPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                bizType,
                ActivityHttpIds.parseOptionalPositive(bizId, "bizId"),
                ActivityHttpIds.parseOptionalPositive(customerId, "customerId"),
                ActivityHttpIds.parseOptionalPositive(contactId, "contactId"),
                followUpWay,
                keyword);
    }
}
