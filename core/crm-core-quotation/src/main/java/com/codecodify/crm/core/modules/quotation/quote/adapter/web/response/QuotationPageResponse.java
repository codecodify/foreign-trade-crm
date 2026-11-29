package com.codecodify.crm.core.modules.quotation.quote.adapter.web.response;

import java.util.List;

/**
 * 外贸报价单分页查询响应。
 */
public record QuotationPageResponse(long total, List<QuotationResponse> list) {

    public QuotationPageResponse {
        list = List.copyOf(list);
    }
}
