package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 产品 CSV 导入单行预览状态与错误提示。
 */
public record ProductCsvImportRowView(
        int rowNo,
        String status,
        String duplicateMessage,
        boolean blocked,
        List<ProductCsvImportError> errors,
        ProductCsvImportRowData data) {

    public ProductCsvImportRowView {
        Objects.requireNonNull(errors, "errors 不能为空");
        errors = List.copyOf(errors);
    }
}
