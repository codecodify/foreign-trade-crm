package com.codecodify.crm.core.modules.quotation.quote.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 外贸报价单产品明细项不可变值对象：
 * 记录建单时的产品 ID、SKU、品名、单位、采购数量、阶梯建议单价、拟报单价、行小计金额、是否低于 MOQ 与是否低于产品底价红线。
 */
public record QuotationItem(
        Long id,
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

    private static final int MAX_REMARK_LEN = 500;

    public QuotationItem {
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
            throw new InvalidParameterException("报价数量 quantity 必须大于等于 1");
        }
        recommendedUnitPrice = QuotationTermsAndPricing.normalizeNonNegativeAmount(
                recommendedUnitPrice, "recommendedUnitPrice");
        unitPrice = QuotationTermsAndPricing.normalizeNonNegativeAmount(unitPrice, "unitPrice");
        totalPrice = unitPrice
                .multiply(BigDecimal.valueOf(quantity))
                .setScale(QuotationTermsAndPricing.MONEY_SCALE, RoundingMode.HALF_UP);
        if (remark != null) {
            String trimmed = remark.trim();
            if (trimmed.length() > MAX_REMARK_LEN) {
                throw new InvalidParameterException("报价明细备注长度不能超过 " + MAX_REMARK_LEN + " 个字符");
            }
            remark = trimmed.isEmpty() ? null : trimmed;
        }
    }

    public static QuotationItem of(
            long productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal recommendedUnitPrice,
            BigDecimal unitPrice,
            boolean belowMoq,
            boolean belowFloorPrice,
            String remark) {
        return new QuotationItem(
                null,
                productId,
                sku.trim(),
                productName.trim(),
                unit,
                quantity,
                recommendedUnitPrice,
                unitPrice,
                null,
                belowMoq,
                belowFloorPrice,
                remark);
    }
}
