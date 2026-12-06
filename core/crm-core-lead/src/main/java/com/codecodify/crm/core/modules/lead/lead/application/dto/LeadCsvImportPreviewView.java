package com.codecodify.crm.core.modules.lead.lead.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 线索 CSV 批量导入预览结果。
 */
public record LeadCsvImportPreviewView(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        List<LeadCsvImportRowView> rows) {

    public LeadCsvImportPreviewView {
        Objects.requireNonNull(rows, "rows 不能为空");
        rows = List.copyOf(rows);
    }
}
