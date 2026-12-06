package com.codecodify.crm.core.modules.customer.profile.adapter.web.response;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportError;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportResultView;

import java.util.List;

/**
 * 客户 CSV 批量导入提交结果响应。
 */
public record CustomerCsvImportResultResponse(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<FailureItem> failures) {

    public static CustomerCsvImportResultResponse from(CustomerCsvImportResultView view) {
        return new CustomerCsvImportResultResponse(
                view.totalCount(),
                view.importedCount(),
                view.skippedCount(),
                view.failures().stream().map(FailureItem::from).toList());
    }

    /** 导入失败行明细。 */
    public record FailureItem(int rowNo, String field, String message) {
        static FailureItem from(CustomerCsvImportError error) {
            return new FailureItem(error.rowNo(), error.field(), error.message());
        }
    }
}
