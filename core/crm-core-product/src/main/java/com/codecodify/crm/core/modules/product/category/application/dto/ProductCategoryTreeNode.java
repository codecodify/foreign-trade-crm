package com.codecodify.crm.core.modules.product.category.application.dto;

import java.util.List;

/**
 * 产品分类树节点只读视图。
 */
public record ProductCategoryTreeNode(
        long id,
        long parentId,
        String name,
        String code,
        Long ownerUserId,
        String ownerUserName,
        int sort,
        int status,
        List<ProductCategoryTreeNode> children) {

    public ProductCategoryTreeNode {
        children = children == null ? List.of() : List.copyOf(children);
    }
}
