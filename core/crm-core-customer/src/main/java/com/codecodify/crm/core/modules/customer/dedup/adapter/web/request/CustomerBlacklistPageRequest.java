package com.codecodify.crm.core.modules.customer.dedup.adapter.web.request;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistPageQuery;

/**
 * 建档黑名单分页查询请求。
 */
public record CustomerBlacklistPageRequest(
        Integer pageNo,
        Integer pageSize,
        Integer matchType,
        Integer status,
        String keyword) {

    public BlacklistPageQuery toQuery() {
        return new BlacklistPageQuery(
                pageNo == null ? BlacklistPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? BlacklistPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                matchType,
                status,
                keyword);
    }
}
