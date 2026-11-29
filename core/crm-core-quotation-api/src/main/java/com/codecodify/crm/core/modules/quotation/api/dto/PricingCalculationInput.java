package com.codecodify.crm.core.modules.quotation.api.dto;

import java.math.BigDecimal;

/**
 * 外贸报价单整单金额与折扣试算输入参数。
 */
public record PricingCalculationInput(
        String currency,
        String incoterm,
        BigDecimal itemsTotalAmount,
        BigDecimal discountPercent,
        BigDecimal freightAmount,
        BigDecimal insuranceAmount,
        boolean hasAnyBelowFloorPrice) {
}
