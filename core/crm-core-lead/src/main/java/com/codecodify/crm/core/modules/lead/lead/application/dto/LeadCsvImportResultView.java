package com.codecodify.crm.core.modules.lead.lead.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 线索 CSV 批量导入执行结果。
 */
public record LeadCsvImportResultView(
        int totalCount,
        int importedCount,
        int skippedCount,
        List<LeadCsvImportError> failures) {

    public LeadCsvImportResultView {
        Objects.requireNonNull(failures, "failures 不能为空");
        failures = List.copyOf(failures);
    }
}
