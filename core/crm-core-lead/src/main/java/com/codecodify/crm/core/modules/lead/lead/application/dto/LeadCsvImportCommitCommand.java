package com.codecodify.crm.core.modules.lead.lead.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.List;

/**
 * 线索 CSV 批量导入正式提交命令。
 */
public record LeadCsvImportCommitCommand(List<LeadCsvImportRowData> rows) {

    public LeadCsvImportCommitCommand {
        if (rows == null || rows.isEmpty()) {
            throw new InvalidParameterException("待导入线索列表不能为空");
        }
        if (rows.size() > 500) {
            throw new InvalidParameterException("单次最多导入 500 条线索记录");
        }
        rows = List.copyOf(rows);
    }
}
