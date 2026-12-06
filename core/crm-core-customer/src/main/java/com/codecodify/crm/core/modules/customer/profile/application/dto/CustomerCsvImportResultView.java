package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 客户 CSV 批量导入执行结果。
 */
public record CustomerCsvImportResultView(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<CustomerCsvImportError> failures) {

    public CustomerCsvImportResultView {
        Objects.requireNonNull(failures, "failures 不能为空");
        failures = List.copyOf(failures);
    }
}
