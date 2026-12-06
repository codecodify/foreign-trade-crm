package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 客户 CSV 批量导入预览结果。
 */
public record CustomerCsvImportPreviewView(
        int totalRows,
        int validRows,
        int duplicateRows,
        int errorRows,
        int remainingPrivateQuota,
        List<CustomerCsvImportRowView> rows) {

    public CustomerCsvImportPreviewView {
        Objects.requireNonNull(rows, "rows 不能为空");
        rows = List.copyOf(rows);
    }
}
