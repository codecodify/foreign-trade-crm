package com.codecodify.crm.core.modules.order.api.dto;

import java.math.BigDecimal;

/**
 * 跨模块外贸销售订单产品明细只读 DTO。
 */
public record OrderItemDto(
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
