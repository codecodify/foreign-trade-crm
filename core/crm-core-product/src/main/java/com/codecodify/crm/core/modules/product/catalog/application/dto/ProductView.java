package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 外贸产品档案只读视图。
 */
public record ProductView(
        long id,
        String sku,
        String name,
        String nameEn,
        long categoryId,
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
        List<ProductPriceTierView> priceTiers,
        Instant createTime) {

    public ProductView {
        priceTiers = priceTiers == null ? List.of() : List.copyOf(priceTiers);
    }

    /** 附加分类名称、数量价格阶梯，并根据 canViewCostPrice 权限决定是否隐藏底价与成本价。 */
    public ProductView withEnrichmentAndPriceMask(
            String categoryDisplayName,
            List<ProductPriceTierView> tiers,
            boolean canViewCostPrice) {
        return new ProductView(
                id,
                sku,
                name,
                nameEn,
                categoryId,
                categoryDisplayName,
                unit,
                moq,
                spec,
                hsCode,
                currency,
                basePrice,
                canViewCostPrice ? floorPrice : null,
                canViewCostPrice ? costPrice : null,
                status,
                remark,
                tiers,
                createTime);
    }
}
