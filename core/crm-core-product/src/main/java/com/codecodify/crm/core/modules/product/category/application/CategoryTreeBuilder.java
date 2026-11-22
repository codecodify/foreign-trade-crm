package com.codecodify.crm.core.modules.product.category.application;

import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryTreeNode;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 产品分类树纯内存组装器（包内可见）：
 * 按 sort 升序、id 升序递归构建多级分类树；若某节点的父节点不在当前过滤结果集内则作为顶层节点挂载。
 */
@Component
final class CategoryTreeBuilder {

    private static final Comparator<ProductCategoryView> NODE_ORDER =
            Comparator.comparingInt(ProductCategoryView::sort)
                    .thenComparingLong(ProductCategoryView::id);

    List<ProductCategoryTreeNode> buildTree(List<ProductCategoryView> flatList) {
        if (flatList == null || flatList.isEmpty()) {
            return List.of();
        }
        Set<Long> visibleIds = flatList.stream()
                .map(ProductCategoryView::id)
                .collect(Collectors.toSet());
        Map<Long, List<ProductCategoryView>> childrenByParent = flatList.stream()
                .sorted(NODE_ORDER)
                .collect(Collectors.groupingBy(
                        c -> visibleIds.contains(c.parentId()) ? c.parentId() : 0L));

        return buildNodes(0L, childrenByParent);
    }

    private List<ProductCategoryTreeNode> buildNodes(
            long parentId,
            Map<Long, List<ProductCategoryView>> childrenByParent) {
        List<ProductCategoryView> current = childrenByParent.get(parentId);
        if (current == null || current.isEmpty()) {
            return List.of();
        }
        return current.stream()
                .map(c -> new ProductCategoryTreeNode(
                        c.id(),
                        c.parentId(),
                        c.name(),
                        c.code(),
                        c.ownerUserId(),
                        c.ownerUserName(),
                        c.sort(),
                        c.status(),
                        buildNodes(c.id(), childrenByParent)))
                .toList();
    }
}
