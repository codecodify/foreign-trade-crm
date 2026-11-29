package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryPageQuery;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.InquiryHttpIds;

/**
 * 外贸询盘分页查询 HTTP 请求参数。
 */
public record InquiryPageRequest(
        Integer pageNo,
        Integer pageSize,
        Integer status,
        String grade,
        String source,
        String ownerUserId,
        Boolean pendingPool,
        String keyword) {

    public InquiryPageQuery toQuery() {
        return new InquiryPageQuery(
                pageNo == null ? InquiryPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? InquiryPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                status,
                grade,
                source,
                InquiryHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                Boolean.TRUE.equals(pendingPool),
                keyword);
    }
}
