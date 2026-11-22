package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.math.BigDecimal;

/**
 * 报价单价与底价红线试算只读视图。
 */
public record ProductPriceEvaluationView(
        long productId,
        String sku,
        String currency,
        int quantity,
        int moq,
        boolean belowMoq,
        BigDecimal recommendedUnitPrice,
        BigDecimal quotedUnitPrice,
        boolean belowFloorPrice) {
}
