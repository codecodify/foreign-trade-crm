package com.codecodify.crm.core.modules.customer.profile.adapter.web.response;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportError;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportPreviewView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowData;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowView;

import java.util.List;

/**
 * 客户 CSV 批量导入预览响应。
 */
public record CustomerCsvImportPreviewResponse(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        int remainingPrivateQuota,
        List<RowPreviewItem> rows) {

    public static CustomerCsvImportPreviewResponse from(CustomerCsvImportPreviewView view) {
        return new CustomerCsvImportPreviewResponse(
                view.totalRows(),
                view.validRows(),
                view.duplicateRows(),
                view.errorRows(),
                view.remainingPrivateQuota(),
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

        static RowPreviewItem from(CustomerCsvImportRowView row) {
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
        static ErrorItem from(CustomerCsvImportError error) {
            return new ErrorItem(error.rowNo(), error.field(), error.message());
        }
    }

    /** 单行结构化客户字段。 */
    public record RowData(
            int rowNo,
            String name,
            String website,
            String countryCode,
            String level,
            String source,
            String tags,
            String remark,
            String contactName,
            String contactTitle,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp) {

        static RowData from(CustomerCsvImportRowData data) {
            if (data == null) {
                return null;
            }
            return new RowData(
                    data.rowNo(),
                    data.name(),
                    data.website(),
                    data.countryCode(),
                    data.level(),
                    data.source(),
                    data.tags(),
                    data.remark(),
                    data.contactName(),
                    data.contactTitle(),
                    data.contactEmail(),
                    data.contactMobile(),
                    data.contactWhatsapp());
        }
    }
}
