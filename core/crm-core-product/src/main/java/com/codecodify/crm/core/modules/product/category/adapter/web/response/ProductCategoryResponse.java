package com.codecodify.crm.core.modules.product.category.adapter.web.response;

import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.support.web.binding.ProductHttpIds;

import java.time.Instant;

/**
 * 产品分类详情响应 DTO。
 */
public record ProductCategoryResponse(
        String id,
        String parentId,
        String ancestors,
        String name,
        String code,
        String ownerUserId,
        String ownerUserName,
        int sort,
        int status,
        Instant createTime) {

    public static ProductCategoryResponse from(ProductCategoryView view) {
        return new ProductCategoryResponse(
                Long.toString(view.id()),
                Long.toString(view.parentId()),
                view.ancestors(),
                view.name(),
                view.code(),
                ProductHttpIds.format(view.ownerUserId()),
                view.ownerUserName(),
                view.sort(),
                view.status(),
                view.createTime());
    }
}
