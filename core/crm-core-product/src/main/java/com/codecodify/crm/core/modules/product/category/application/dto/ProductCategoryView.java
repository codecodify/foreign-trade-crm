package com.codecodify.crm.core.modules.product.category.application.dto;

import java.time.Instant;

/**
 * 产品分类只读视图。
 */
public record ProductCategoryView(
        long id,
        long parentId,
        String ancestors,
        String name,
        String code,
        Long ownerUserId,
        String ownerUserName,
        int sort,
        int status,
        Instant createTime) {

    public ProductCategoryView withOwnerUserName(String ownerName) {
        return new ProductCategoryView(
                id, parentId, ancestors, name, code, ownerUserId, ownerName, sort, status, createTime);
    }
}
