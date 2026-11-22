package com.codecodify.crm.core.modules.product.catalog.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;

/**
 * 单条产品数量价格阶梯写入命令。
 */
public record PriceTierCommand(
        int minQuantity,
        Integer maxQuantity,
        BigDecimal unitPrice) {

    public PriceTierCommand {
        if (minQuantity < 1) {
            throw new InvalidParameterException("minQuantity 必须大于等于 1");
        }
        if (unitPrice == null || unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("unitPrice 必须大于 0");
        }
    }
}
