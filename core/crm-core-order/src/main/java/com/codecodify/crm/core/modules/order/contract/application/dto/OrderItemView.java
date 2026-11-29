package com.codecodify.crm.core.modules.order.contract.application.dto;

import java.math.BigDecimal;

/**
 * 销售订单产品明细只读视图。
 */
public record OrderItemView(
        long id,
        long orderId,
        long productId,
        String sku,
        String productName,
        String unit,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        String remark) {
}
