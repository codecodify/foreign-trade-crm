package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportCommitCommand;
import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadCsvImportRowData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 线索 CSV 批量导入正式提交请求。
 */
public record LeadCsvImportCommitRequest(
        @NotEmpty(message = "待导入线索行不能为空")
        @Size(max = 500, message = "单次最多导入 500 条线索记录")
        @Valid
        List<RowItem> rows) {

    public LeadCsvImportCommitCommand toCommand() {
        return new LeadCsvImportCommitCommand(rows.stream()
                .map(row -> new LeadCsvImportRowData(
                        row.rowNo(),
                        row.name(),
                        row.contactName(),
                        row.contactTitle(),
                        row.contactEmail(),
                        row.contactMobile(),
                        row.contactWhatsapp(),
                        row.website(),
                        row.countryCode(),
                        row.source(),
                        row.productInterest(),
                        row.remark()))
                .toList());
    }

    /** 单行待导入线索数据。 */
    public record RowItem(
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
    }
}
