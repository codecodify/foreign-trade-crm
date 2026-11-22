package com.codecodify.crm.core.modules.product.catalog.adapter.web.response;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 产品详情与列表条目响应 DTO。
 */
public record ProductResponse(
        String id,
        String sku,
        String name,
        String nameEn,
        String categoryId,
        String categoryName,
        String unit,
        int moq,
        String spec,
        String hsCode,
        String currency,
        BigDecimal basePrice,
        BigDecimal floorPrice,
        BigDecimal costPrice,
        int status,
        String remark,
        List<PriceTierResponse> priceTiers,
        Instant createTime) {

    public ProductResponse {
        priceTiers = priceTiers == null ? List.of() : List.copyOf(priceTiers);
    }

    public static ProductResponse from(ProductView view) {
        return new ProductResponse(
                Long.toString(view.id()),
                view.sku(),
                view.name(),
                view.nameEn(),
                Long.toString(view.categoryId()),
                view.categoryName(),
                view.unit(),
                view.moq(),
                view.spec(),
                view.hsCode(),
                view.currency(),
                view.basePrice(),
                view.floorPrice(),
                view.costPrice(),
                view.status(),
                view.remark(),
                view.priceTiers().stream().map(PriceTierResponse::from).toList(),
                view.createTime());
    }

    public record PriceTierResponse(
            String id,
            String productId,
            int minQuantity,
            Integer maxQuantity,
            BigDecimal unitPrice) {

        public static PriceTierResponse from(ProductPriceTierView tier) {
            return new PriceTierResponse(
                    Long.toString(tier.id()),
                    Long.toString(tier.productId()),
                    tier.minQuantity(),
                    tier.maxQuantity(),
                    tier.unitPrice());
        }
    }
}
