package com.codecodify.crm.core.modules.product.catalog.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;
import java.util.List;

/**
 * 新建外贸产品档案命令。
 */
public record ProductCreateCommand(
        String sku,
        String name,
        String nameEn,
        long categoryId,
        String unit,
        Integer moq,
        String spec,
        String hsCode,
        String currency,
        BigDecimal basePrice,
        BigDecimal floorPrice,
        BigDecimal costPrice,
        Integer status,
        String remark,
        List<PriceTierCommand> priceTiers) {

    public ProductCreateCommand {
        if (sku == null || sku.isBlank() || sku.trim().length() > 64) {
            throw new InvalidParameterException("sku 长度需在 1..64 之间");
        }
        if (name == null || name.isBlank() || name.trim().length() > 128) {
            throw new InvalidParameterException("name 长度需在 1..128 之间");
        }
        if (categoryId <= 0L) {
            throw new InvalidParameterException("categoryId 必须大于 0");
        }
        if (basePrice == null) {
            throw new InvalidParameterException("basePrice 不能为空");
        }
        priceTiers = priceTiers == null ? List.of() : List.copyOf(priceTiers);
    }
}
