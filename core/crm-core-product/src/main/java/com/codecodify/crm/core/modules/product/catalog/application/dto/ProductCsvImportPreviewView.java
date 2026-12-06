package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 产品 CSV 批量导入预览结果。
 */
public record ProductCsvImportPreviewView(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        List<ProductCsvImportRowView> rows) {

    public ProductCsvImportPreviewView {
        Objects.requireNonNull(rows, "rows 不能为空");
        rows = List.copyOf(rows);
    }
}
