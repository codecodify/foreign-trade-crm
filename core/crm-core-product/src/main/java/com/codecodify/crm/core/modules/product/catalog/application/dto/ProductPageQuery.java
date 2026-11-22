package com.codecodify.crm.core.modules.product.catalog.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

/**
 * 产品分页查询条件。
 */
public record ProductPageQuery(
        int pageNo,
        int pageSize,
        Long categoryId,
        Integer status,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public ProductPageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 最小为 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (categoryId != null && categoryId <= 0L) {
            throw new InvalidParameterException("categoryId 必须大于 0");
        }
    }

    public static ProductPageQuery defaultQuery() {
        return new ProductPageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null);
    }
}
