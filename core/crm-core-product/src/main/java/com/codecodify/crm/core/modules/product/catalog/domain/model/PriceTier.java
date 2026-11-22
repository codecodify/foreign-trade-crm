package com.codecodify.crm.core.modules.product.catalog.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;

import java.math.BigDecimal;

/**
 * 单条产品数量价格阶梯不可变值对象。
 *
 * @param id          持久化雪花 ID（新建未落盘时为 null）
 * @param minQuantity 阶梯起始数量（含，>= 1）
 * @param maxQuantity 阶梯上限数量（含，为 null 表示不限上限）
 * @param unitPrice   该数量区间对应的销售单价（> 0，4 位小数 HALF_UP）
 */
public record PriceTier(
        Long id,
        int minQuantity,
        Integer maxQuantity,
        BigDecimal unitPrice) {

    public PriceTier {
        if (minQuantity < 1) {
            throw new InvalidParameterException("价格阶梯起始数量 minQuantity 必须大于等于 1");
        }
        if (maxQuantity != null && maxQuantity < minQuantity) {
            throw new BusinessException(ProductErrorCodes.PRODUCT_TIER_RANGE_OVERLAP);
        }
        if (unitPrice == null) {
            throw new InvalidParameterException("价格阶梯单价 unitPrice 不能为空");
        }
        unitPrice = ProductPricing.scaleMoney(unitPrice);
        if (unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            throw new InvalidParameterException("价格阶梯单价 unitPrice 必须大于 0");
        }
    }

    /** 判断给定采购数量是否命中本阶梯区间 [minQuantity, maxQuantity]。 */
    public boolean matches(int quantity) {
        return quantity >= minQuantity && (maxQuantity == null || quantity <= maxQuantity);
    }
}
