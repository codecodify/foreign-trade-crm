package com.codecodify.crm.core.modules.product.category.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 新建产品分类命令。
 */
public record ProductCategoryCreateCommand(
        Long parentId,
        String name,
        String code,
        Long ownerUserId,
        Integer sort,
        Integer status) {

    public ProductCategoryCreateCommand {
        parentId = parentId == null ? 0L : parentId;
        if (parentId < 0L) {
            throw new InvalidParameterException("parentId 不能为负数");
        }
        if (name == null || name.isBlank() || name.trim().length() > 64) {
            throw new InvalidParameterException("name 长度需在 1..64 之间");
        }
        if (code == null || code.isBlank() || code.trim().length() > 64) {
            throw new InvalidParameterException("code 长度需在 1..64 之间");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
