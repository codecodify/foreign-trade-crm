package com.codecodify.crm.core.modules.product.api.dto;

/**
 * 跨模块产品分类只读 DTO。
 */
public record ProductCategoryDto(
        long id,
        long parentId,
        String ancestors,
        String name,
        String code,
        Long ownerUserId,
        int sort,
        int status) {
}
