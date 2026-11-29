package com.codecodify.crm.core.modules.receipt.payment.adapter.web.response;

import java.util.List;

/**
 * 回款单分页列表 HTTP 响应体。
 */
public record ReceiptPageResponse(long total, List<ReceiptResponse> list) {

    public ReceiptPageResponse {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
