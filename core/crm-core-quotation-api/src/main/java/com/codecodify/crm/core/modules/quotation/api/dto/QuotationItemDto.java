package com.codecodify.crm.core.modules.quotation.api.dto;

import java.math.BigDecimal;

/**
 * 跨模块外贸报价单产品明细只读视图 DTO。
 */
public record QuotationItemDto(
        long id,
        long quotationId,
        long productId,
        String sku,
        String productName,
        String unit,
        int quantity,
        BigDecimal recommendedUnitPrice,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        boolean belowMoq,
        boolean belowFloorPrice,
        String remark) {
}
