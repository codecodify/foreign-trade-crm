package com.codecodify.crm.core.modules.receipt.payment.adapter.web.response;

import java.util.List;

/**
 * 回款计划分页列表 HTTP 响应体。
 */
public record ReceiptPlanPageResponse(long total, List<ReceiptPlanResponse> list) {

    public ReceiptPlanPageResponse {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
