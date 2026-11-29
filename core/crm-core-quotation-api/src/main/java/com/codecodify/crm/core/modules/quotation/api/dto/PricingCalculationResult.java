package com.codecodify.crm.core.modules.quotation.api.dto;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 外贸报价单整单计价与是否触发审批红线的输出结论。
 */
public record PricingCalculationResult(
        BigDecimal itemsTotalAmount,
        BigDecimal discountedGoodsAmount,
        BigDecimal totalAmount,
        boolean approvalRequired) {

    public PricingCalculationResult {
        Objects.requireNonNull(itemsTotalAmount, "itemsTotalAmount 不能为空");
        Objects.requireNonNull(discountedGoodsAmount, "discountedGoodsAmount 不能为空");
        Objects.requireNonNull(totalAmount, "totalAmount 不能为空");
    }
}
