package com.codecodify.crm.core.modules.product.catalog.adapter.web.response;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceEvaluationView;

import java.math.BigDecimal;

/**
 * 报价单价与底价红线试算响应 DTO。
 */
public record ProductPriceEvaluationResponse(
        String productId,
        String sku,
        String currency,
        int quantity,
        int moq,
        boolean belowMoq,
        BigDecimal recommendedUnitPrice,
        BigDecimal quotedUnitPrice,
        boolean belowFloorPrice) {

    public static ProductPriceEvaluationResponse from(ProductPriceEvaluationView view) {
        return new ProductPriceEvaluationResponse(
                Long.toString(view.productId()),
                view.sku(),
                view.currency(),
                view.quantity(),
                view.moq(),
                view.belowMoq(),
                view.recommendedUnitPrice(),
                view.quotedUnitPrice(),
                view.belowFloorPrice());
    }
}
