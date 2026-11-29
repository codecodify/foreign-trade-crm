package com.codecodify.crm.core.modules.opportunity.pipeline.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 商机意向产品明细项不可变值对象：
 * 记录建单时的产品 ID、SKU、产品名称、计量单位、意向数量、预计单价与自动计算的行小计金额。
 */
public record OpportunityItem(
        Long id,
        long productId,
        String sku,
        String productName,
        String unit,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        String remark) {

    private static final int MAX_REMARK_LEN = 500;

    public OpportunityItem {
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (sku == null || sku.isBlank()) {
            throw new InvalidParameterException("产品 sku 不能为空");
        }
        if (productName == null || productName.isBlank()) {
            throw new InvalidParameterException("产品名称不能为空");
        }
        unit = (unit == null || unit.isBlank()) ? "PCS" : unit.trim();
        if (quantity < 1) {
            throw new InvalidParameterException("产品意向数量 quantity 必须大于等于 1");
        }
        unitPrice = OpportunityForecast.normalizeNonNegativeAmount(unitPrice, "unitPrice");
        totalPrice = unitPrice
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(OpportunityForecast.MONEY_SCALE, RoundingMode.HALF_UP);
        if (remark != null) {
            String trimmed = remark.trim();
            if (trimmed.length() > MAX_REMARK_LEN) {
                throw new InvalidParameterException("产品明细备注长度不能超过 " + MAX_REMARK_LEN + " 个字符");
            }
            remark = trimmed.isEmpty() ? null : trimmed;
        }
    }

    public static OpportunityItem of(
            long productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal unitPrice,
            String remark) {
        return new OpportunityItem(
                null,
                productId,
                sku.trim(),
                productName.trim(),
                unit,
                quantity,
                unitPrice,
                null,
                remark);
    }
}
