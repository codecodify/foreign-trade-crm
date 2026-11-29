package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 外贸商机分页查询条件。
 */
public record OpportunityPageQuery(
        int pageNo,
        int pageSize,
        Long customerId,
        String stage,
        Long ownerUserId,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public OpportunityPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 必须大于等于 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        stage = (stage == null || stage.isBlank()) ? null : stage.trim();
        keyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    public static OpportunityPageQuery defaultQuery() {
        return new OpportunityPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null, null);
    }
}
