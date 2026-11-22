package com.codecodify.crm.core.modules.product.catalog.adapter.web.response;

import java.util.List;

/**
 * 产品分页查询响应。
 */
public record ProductPageResponse(long total, List<ProductResponse> list) {

    public ProductPageResponse {
        list = List.copyOf(list);
    }
}
