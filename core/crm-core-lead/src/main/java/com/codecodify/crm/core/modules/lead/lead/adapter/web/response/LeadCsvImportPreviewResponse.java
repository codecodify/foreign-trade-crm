package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportError;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportPreviewView;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowData;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowView;

import java.util.List;

/**
 * 线索 CSV 批量导入预览响应。
 */
public record LeadCsvImportPreviewResponse(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        List<RowPreviewItem> rows) {

    public static LeadCsvImportPreviewResponse from(LeadCsvImportPreviewView view) {
        return new LeadCsvImportPreviewResponse(
                view.totalRows(),
                view.validRows(),
                view.duplicateRows(),
                view.errorRows(),
                view.rows().stream().map(RowPreviewItem::from).toList());
    }

    /** 单行预览结果。 */
    public record RowPreviewItem(
            int rowNo,
            String status,
            String duplicateMessage,
            boolean blocked,
            List<ErrorItem> errors,
            RowData data) {

        static RowPreviewItem from(LeadCsvImportRowView row) {
            return new RowPreviewItem(
                    row.rowNo(),
                    row.status(),
                    row.duplicateMessage(),
                    row.blocked(),
                    row.errors().stream().map(ErrorItem::from).toList(),
                    RowData.from(row.data()));
        }
    }

    /** 行级校验错误明细。 */
    public record ErrorItem(int rowNo, String field, String message) {
        static ErrorItem from(LeadCsvImportError error) {
            return new ErrorItem(error.rowNo(), error.field(), error.message());
        }
    }

    /** 单行结构化线索字段。 */
    public record RowData(
            int rowNo,
            String name,
            String contactName,
            String contactTitle,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp,
            String website,
            String countryCode,
            String source,
            String productInterest,
            String remark) {

        static RowData from(LeadCsvImportRowData data) {
            if (data == null) {
                return null;
            }
            return new RowData(
                    data.rowNo(),
                    data.name(),
                    data.contactName(),
                    data.contactTitle(),
                    data.contactEmail(),
                    data.contactMobile(),
                    data.contactWhatsapp(),
                    data.website(),
                    data.countryCode(),
                    data.source(),
                    data.productInterest(),
                    data.remark());
        }
    }
}
