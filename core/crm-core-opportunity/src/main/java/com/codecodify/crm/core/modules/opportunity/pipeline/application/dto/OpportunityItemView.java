package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import java.math.BigDecimal;

/**
 * 商机意向产品明细只读视图。
 */
public record OpportunityItemView(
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
