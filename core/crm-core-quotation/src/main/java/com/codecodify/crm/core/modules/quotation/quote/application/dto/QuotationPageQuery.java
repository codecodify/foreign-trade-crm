package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 外贸报价单分页查询条件。
 */
public record QuotationPageQuery(
        int pageNo,
        int pageSize,
        Long customerId,
        Long opportunityId,
        Integer status,
        Long ownerUserId,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public QuotationPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 必须大于等于 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (customerId != null && customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (opportunityId != null && opportunityId <= 0L) {
            throw new InvalidParameterException("opportunityId 必须大于 0");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        keyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    public static QuotationPageQuery defaultQuery() {
        return new QuotationPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null, null, null);
    }
}
