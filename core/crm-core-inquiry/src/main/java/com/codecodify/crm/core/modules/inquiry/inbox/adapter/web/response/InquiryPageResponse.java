package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response;

import java.util.List;

/**
 * 外贸询盘分页查询响应。
 */
public record InquiryPageResponse(long total, List<InquiryResponse> list) {

    public InquiryPageResponse {
        list = List.copyOf(list);
    }
}
