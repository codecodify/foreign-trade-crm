package com.codecodify.crm.core.modules.product.catalog.adapter.web.response;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportError;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductCsvImportResultView;

import java.util.List;

/**
 * 产品 CSV 批量导入提交结果响应。
 */
public record ProductCsvImportResultResponse(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<FailureItem> failures) {

    public static ProductCsvImportResultResponse from(ProductCsvImportResultView view) {
        return new ProductCsvImportResultResponse(
                view.totalCount(),
                view.importedCount(),
                view.skippedCount(),
                view.failures().stream().map(FailureItem::from).toList());
    }

    /** 导入失败行明细。 */
    public record FailureItem(int rowNo, String field, String message) {
        static FailureItem from(ProductCsvImportError error) {
            return new FailureItem(error.rowNo(), error.field(), error.message());
        }
    }
}
