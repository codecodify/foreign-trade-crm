package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.util.List;

/**
 * 产品分页只读视图。
 */
public record ProductPageView(long total, List<ProductView> items) {

    public ProductPageView {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
