package com.codecodify.crm.core.modules.product.catalog.adapter.web.request;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageQuery;
import com.codecodify.crm.core.modules.product.support.web.binding.ProductHttpIds;

/**
 * 产品分页查询请求参数。
 */
public record ProductPageRequest(
        Integer pageNo,
        Integer pageSize,
        String categoryId,
        Integer status,
        String keyword) {

    public ProductPageQuery toQuery() {
        return new ProductPageQuery(
                pageNo == null ? ProductPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? ProductPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                ProductHttpIds.parseOptionalPositive(categoryId, "categoryId"),
                status,
                keyword);
    }
}
