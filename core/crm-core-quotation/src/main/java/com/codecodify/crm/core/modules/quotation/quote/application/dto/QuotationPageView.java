package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import java.util.List;

/**
 * 外贸报价单分页查询结果视图。
 */
public record QuotationPageView(long total, List<QuotationView> items) {

    public QuotationPageView {
        items = List.copyOf(items);
    }
}
