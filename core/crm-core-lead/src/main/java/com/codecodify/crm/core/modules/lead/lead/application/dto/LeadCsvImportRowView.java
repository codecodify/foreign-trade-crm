package com.codecodify.crm.core.modules.lead.lead.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 线索 CSV 导入单行预览状态与错误提示。
 */
public record LeadCsvImportRowView(
        int rowNo,
        String status,
        String duplicateMessage,
        boolean blocked,
        List<LeadCsvImportError> errors,
        LeadCsvImportRowData data) {

    public LeadCsvImportRowView {
        Objects.requireNonNull(errors, "errors 不能为空");
        errors = List.copyOf(errors);
    }
}
