package com.codecodify.crm.core.modules.opportunity.api.dto;

import java.math.BigDecimal;

/**
 * 跨模块商机意向产品明细只读视图 DTO。
 */
public record OpportunityItemDto(
        long id,
        long opportunityId,
        long productId,
        String sku,
        String productName,
        String unit,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        String remark) {
}
