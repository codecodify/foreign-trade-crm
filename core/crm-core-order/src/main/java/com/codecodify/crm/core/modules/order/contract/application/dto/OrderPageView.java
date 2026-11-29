package com.codecodify.crm.core.modules.order.contract.application.dto;

import java.util.List;

/**
 * 销售订单分页只读视图。
 */
public record OrderPageView(long total, List<OrderView> items) {

    public OrderPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
