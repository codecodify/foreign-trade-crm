package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 外贸询盘分页查询条件（支持按待领池 pendingPool=true 查询待抢单询盘）。
 */
public record InquiryPageQuery(
        int pageNo,
        int pageSize,
        Integer status,
        String grade,
        String source,
        Long ownerUserId,
        boolean pendingPool,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public InquiryPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 必须大于等于 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        grade = (grade == null || grade.isBlank()) ? null : grade.trim();
        source = (source == null || source.isBlank()) ? null : source.trim();
        keyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    public static InquiryPageQuery defaultQuery() {
        return new InquiryPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null, null, false, null);
    }
}
