package com.codecodify.crm.core.modules.customer.profile.adapter.web.request;

import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportCommitCommand;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerCsvImportRowData;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * 客户 CSV 批量导入正式提交请求。
 */
public record CustomerCsvImportCommitRequest(
        @NotEmpty(message = "待导入客户行不能为空")
        @Size(max = 500, message = "单次最多导入 500 条客户记录")
        @Valid
        List<RowItem> rows) {

    public CustomerCsvImportCommitCommand toCommand() {
        return new CustomerCsvImportCommitCommand(rows.stream()
                .map(row -> new CustomerCsvImportRowData(
                        row.rowNo(),
                        row.name(),
                        row.website(),
                        row.countryCode(),
                        row.level(),
                        row.source(),
                        row.tags(),
                        row.remark(),
                        row.contactName(),
                        row.contactTitle(),
                        row.contactEmail(),
                        row.contactMobile(),
                        row.contactWhatsapp()))
                .toList());
    }

    /** 单行待导入客户数据。 */
    public record RowItem(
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
    }
}
