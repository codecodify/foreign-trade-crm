package com.codecodify.crm.core.common.csv;

import java.util.List;
import java.util.Objects;

/**
 * 解析后的 CSV 表格结果，包含归一化表头与数据行列表。
 */
public record CsvTable(List<String> headers, List<CsvRow> rows) {

    public CsvTable {
        Objects.requireNonNull(headers, "headers 不能为空");
        Objects.requireNonNull(rows, "rows 不能为空");
        headers = List.copyOf(headers);
        rows = List.copyOf(rows);
    }
}
