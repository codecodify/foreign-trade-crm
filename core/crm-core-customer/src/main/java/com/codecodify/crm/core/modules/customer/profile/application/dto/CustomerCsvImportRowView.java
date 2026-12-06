package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 客户 CSV 导入单行预览状态与错误提示。
 */
public record CustomerCsvImportRowView(
        int rowNo,
        String status,
        String duplicateMessage,
        boolean blocked,
        List<CustomerCsvImportError> errors,
        CustomerCsvImportRowData data) {

    public CustomerCsvImportRowView {
        Objects.requireNonNull(errors, "errors 不能为空");
        errors = List.copyOf(errors);
    }
}
