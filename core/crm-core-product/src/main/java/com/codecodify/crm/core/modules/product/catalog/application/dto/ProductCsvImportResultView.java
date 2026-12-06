package com.codecodify.crm.core.modules.product.catalog.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 产品 CSV 批量导入执行结果。
 */
public record ProductCsvImportResultView(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<ProductCsvImportError> failures) {

    public ProductCsvImportResultView {
        Objects.requireNonNull(failures, "failures 不能为空");
        failures = List.copyOf(failures);
    }
}
