package com.codecodify.crm.core.modules.product.catalog.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.List;

/**
 * 产品 CSV 批量导入正式提交命令。
 */
public record ProductCsvImportCommitCommand(List<ProductCsvImportRowData> rows) {

    public ProductCsvImportCommitCommand {
        if (rows == null || rows.isEmpty()) {
            throw new InvalidParameterException("待导入产品列表不能为空");
        }
        if (rows.size() > 500) {
            throw new InvalidParameterException("单次最多导入 500 条产品记录");
        }
        rows = List.copyOf(rows);
    }
}
