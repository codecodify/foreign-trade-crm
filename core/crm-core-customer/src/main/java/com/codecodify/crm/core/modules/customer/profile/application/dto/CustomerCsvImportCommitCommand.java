package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.List;

/**
 * 客户 CSV 批量导入正式提交命令。
 */
public record CustomerCsvImportCommitCommand(List<CustomerCsvImportRowData> rows) {

    public CustomerCsvImportCommitCommand {
        if (rows == null || rows.isEmpty()) {
            throw new InvalidParameterException("待导入客户列表不能为空");
        }
        if (rows.size() > 500) {
            throw new InvalidParameterException("单次最多导入 500 条客户记录");
        }
        rows = List.copyOf(rows);
    }
}
