package com.codecodify.crm.core.modules.product.category.adapter.web.response;

import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryTreeNode;
import com.codecodify.crm.core.modules.product.support.web.binding.ProductHttpIds;

import java.util.List;

/**
 * 产品分类树节点响应 DTO。
 */
public record ProductCategoryTreeNodeResponse(
        String id,
        String parentId,
        String name,
        String code,
        String ownerUserId,
        String ownerUserName,
        int sort,
        int status,
        List<ProductCategoryTreeNodeResponse> children) {

    public ProductCategoryTreeNodeResponse {
        children = children == null ? List.of() : List.copyOf(children);
    }

    public static ProductCategoryTreeNodeResponse from(ProductCategoryTreeNode node) {
        return new ProductCategoryTreeNodeResponse(
                Long.toString(node.id()),
                Long.toString(node.parentId()),
                node.name(),
                node.code(),
                ProductHttpIds.format(node.ownerUserId()),
                node.ownerUserName(),
                node.sort(),
                node.status(),
                node.children().stream().map(ProductCategoryTreeNodeResponse::from).toList());
    }
}
