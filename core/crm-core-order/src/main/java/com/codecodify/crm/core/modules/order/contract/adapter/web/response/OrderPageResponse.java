package com.codecodify.crm.core.modules.order.contract.adapter.web.response;

import java.util.List;

/**
 * 销售订单分页列表 HTTP 响应体。
 */
public record OrderPageResponse(long total, List<OrderResponse> list) {

    public OrderPageResponse {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
