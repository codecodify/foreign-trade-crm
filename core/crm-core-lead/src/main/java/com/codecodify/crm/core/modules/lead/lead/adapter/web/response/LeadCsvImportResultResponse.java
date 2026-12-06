package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportError;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportResultView;

import java.util.List;

/**
 * 线索 CSV 批量导入提交结果响应。
 */
public record LeadCsvImportResultResponse(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<FailureItem> failures) {

    public static LeadCsvImportResultResponse from(LeadCsvImportResultView view) {
        return new LeadCsvImportResultResponse(
                view.totalCount(),
                view.importedCount(),
                view.skippedCount(),
                view.failures().stream().map(FailureItem::from).toList());
    }

    /** 导入失败行明细。 */
    public record FailureItem(int rowNo, String field, String message) {
        static FailureItem from(LeadCsvImportError error) {
            return new FailureItem(error.rowNo(), error.field(), error.message());
        }
    }
}
