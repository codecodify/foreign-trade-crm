package com.codecodify.crm.core.modules.order.contract.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * 销售订单产品明细行不可变值对象。
 */
public record OrderItem(
        Long id,
        long productId,
        String sku,
        String productName,
        String unit,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal totalPrice,
        String remark) {

    public OrderItem {
        if (id != null && id <= 0L) {
            throw new InvalidParameterException("订单明细 id 必须大于 0");
        }
        if (productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (sku == null || sku.isBlank()) {
            throw new InvalidParameterException("建单时记录的产品 SKU 不能为空");
        }
        sku = sku.trim();
        if (productName == null || productName.isBlank()) {
            throw new InvalidParameterException("建单时记录的产品名称不能为空");
        }
        productName = productName.trim();
        unit = (unit == null || unit.isBlank()) ? "PCS" : unit.trim();
        if (quantity <= 0) {
            throw new InvalidParameterException("订单采购数量 quantity 必须大于等于 1");
        }
        unitPrice = OrderTermsAndPricing.normalizeNonNegativeAmount("unitPrice", unitPrice);
        totalPrice = unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(4, RoundingMode.HALF_UP);
        remark = normalizeRemark(remark);
    }

    public static OrderItem of(
            long productId,
            String sku,
            String productName,
            String unit,
            int quantity,
            BigDecimal unitPrice,
            String remark) {
        return new OrderItem(
                null,
                productId,
                sku,
                productName,
                unit,
                quantity,
                unitPrice,
                BigDecimal.ZERO,
                remark);
    }

    private static String normalizeRemark(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 500) {
            throw new InvalidParameterException("订单明细行备注长度不能超过 500 个字符");
        }
        return trimmed;
    }
}
