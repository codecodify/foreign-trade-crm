package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;

/**
 * 销售订单产品明细写入命令。
 */
public record OrderItemCommand(
        long productId,
        int quantity,
        BigDecimal unitPrice,
        String remark) {

    public OrderItemCommand {
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (quantity <= 0) {
            throw new InvalidParameterException("quantity 必须大于等于 1");
        }
    }
}
