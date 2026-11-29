package com.codecodify.crm.core.modules.quotation.quote.application.dto;

import java.math.BigDecimal;

/**
 * 报价单产品明细只读视图。
 */
public record QuotationItemView(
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
