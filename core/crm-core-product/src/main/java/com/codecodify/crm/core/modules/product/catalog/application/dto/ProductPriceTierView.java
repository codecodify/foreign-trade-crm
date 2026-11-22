package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.math.BigDecimal;

/**
 * 产品数量价格阶梯只读视图。
 */
public record ProductPriceTierView(
        long id,
        long productId,
        int minQuantity,
        Integer maxQuantity,
        BigDecimal unitPrice) {
}
