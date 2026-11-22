package com.codecodify.crm.core.modules.activity.followup.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 跟进记录分页查询条件。
 */
public record FollowUpPageQuery(
        int pageNo,
        int pageSize,
        String bizType,
        Long bizId,
        Long customerId,
        Long contactId,
        String followUpWay,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public FollowUpPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 最小为 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (bizId != null && bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (contactId != null && contactId <= 0L) {
            throw new InvalidParameterException("contactId 必须大于 0");
        }
    }
}
