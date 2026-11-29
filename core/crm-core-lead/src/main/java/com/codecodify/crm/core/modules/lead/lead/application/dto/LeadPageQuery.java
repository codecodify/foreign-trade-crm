package com.codecodify.crm.core.modules.lead.lead.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 外贸线索分页查询条件。
 */
public record LeadPageQuery(
        int pageNo,
        int pageSize,
        Integer status,
        String source,
        Long ownerUserId,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public LeadPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 必须大于等于 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        source = (source == null || source.isBlank()) ? null : source.trim();
        keyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    public static LeadPageQuery defaultQuery() {
        return new LeadPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null, null);
    }
}
