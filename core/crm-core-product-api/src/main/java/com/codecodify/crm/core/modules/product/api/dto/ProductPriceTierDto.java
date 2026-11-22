package com.codecodify.crm.core.modules.product.api.dto;

import java.math.BigDecimal;

/**
 * 跨模块产品数量价格阶梯只读 DTO。
 */
public record ProductPriceTierDto(
        long id,
        long productId,
        int minQuantity,
        Integer maxQuantity,
        BigDecimal unitPrice) {
}
