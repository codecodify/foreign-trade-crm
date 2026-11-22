package com.codecodify.crm.core.modules.product.category.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 局部更新产品分类命令。
 */
public record ProductCategoryUpdateCommand(
        long id,
        FieldChange<Long> parentId,
        FieldChange<String> name,
        FieldChange<String> code,
        FieldChange<Long> ownerUserId,
        FieldChange<Integer> sort,
        FieldChange<Integer> status) {

    public ProductCategoryUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("parentId", parentId);
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNonNull("code", code);
        FieldChange.requireNullable("ownerUserId", ownerUserId);
        FieldChange.requireNonNull("sort", sort);
        FieldChange.requireNonNull("status", status);
    }
}
