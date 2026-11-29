package com.codecodify.crm.core.modules.quotation.quote.adapter.web.request;

import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationPageQuery;
import com.codecodify.crm.core.modules.quotation.support.web.binding.QuotationHttpIds;

/**
 * 外贸报价单分页查询 HTTP 请求参数。
 */
public record QuotationPageRequest(
        Integer pageNo,
        Integer pageSize,
        String customerId,
        String opportunityId,
        Integer status,
        String ownerUserId,
        String keyword) {

    public QuotationPageQuery toQuery() {
        return new QuotationPageQuery(
                pageNo == null ? QuotationPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? QuotationPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                QuotationHttpIds.parseOptionalPositive(customerId, "customerId"),
                QuotationHttpIds.parseOptionalPositive(opportunityId, "opportunityId"),
                status,
                QuotationHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                keyword);
    }
}
