package com.codecodify.crm.core.modules.product.api.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * 跨模块产品档案只读 DTO。
 */
public record ProductDto(
        long id,
        String sku,
        String name,
        String nameEn,
        long categoryId,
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
        List<ProductPriceTierDto> priceTiers,
        Instant createTime) {

    public ProductDto {
        priceTiers = priceTiers == null ? List.of() : List.copyOf(priceTiers);
    }
}
