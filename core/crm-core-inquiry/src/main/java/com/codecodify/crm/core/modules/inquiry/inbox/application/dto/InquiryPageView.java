package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import java.util.List;

/**
 * 外贸询盘分页查询结果视图。
 */
public record InquiryPageView(long total, List<InquiryView> items) {

    public InquiryPageView {
        items = List.copyOf(items);
    }
}
