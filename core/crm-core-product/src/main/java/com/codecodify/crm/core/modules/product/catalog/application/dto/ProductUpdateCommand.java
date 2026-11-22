package com.codecodify.crm.core.modules.product.catalog.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.math.BigDecimal;

/**
 * 局部更新外贸产品档案命令。
 */
public record ProductUpdateCommand(
        long id,
        FieldChange<String> sku,
        FieldChange<String> name,
        FieldChange<String> nameEn,
        FieldChange<Long> categoryId,
        FieldChange<String> unit,
        FieldChange<Integer> moq,
        FieldChange<String> spec,
        FieldChange<String> hsCode,
        FieldChange<String> currency,
        FieldChange<BigDecimal> basePrice,
        FieldChange<BigDecimal> floorPrice,
        FieldChange<BigDecimal> costPrice,
        FieldChange<Integer> status,
        FieldChange<String> remark) {

    public ProductUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("sku", sku);
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNullable("nameEn", nameEn);
        FieldChange.requireNonNull("categoryId", categoryId);
        FieldChange.requireNonNull("unit", unit);
        FieldChange.requireNonNull("moq", moq);
        FieldChange.requireNullable("spec", spec);
        FieldChange.requireNullable("hsCode", hsCode);
        FieldChange.requireNonNull("currency", currency);
        FieldChange.requireNonNull("basePrice", basePrice);
        FieldChange.requireNullable("floorPrice", floorPrice);
        FieldChange.requireNullable("costPrice", costPrice);
        FieldChange.requireNonNull("status", status);
        FieldChange.requireNullable("remark", remark);
    }
}
