package com.codecodify.crm.core.modules.customer.dedup.application.dto;

import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 建档黑名单分页查询条件。
 */
public record BlacklistPageQuery(
        int pageNo,
        int pageSize,
        Integer matchType,
        Integer status,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = PageSize.DEFAULT;

    public BlacklistPageQuery {
        pageNo = pageNo <= 0 ? DEFAULT_PAGE_NO : pageNo;
        pageSize = PageSize.normalize(pageSize);
    }

    public static BlacklistPageQuery defaultQuery() {
        return new BlacklistPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null);
    }
}
