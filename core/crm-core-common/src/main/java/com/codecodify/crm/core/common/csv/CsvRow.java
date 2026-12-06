package com.codecodify.crm.core.common.csv;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * 解析后的单行 CSV 数据记录。
 *
 * @param rowNo 从 1 开始的数据行号（不含表头行）
 * @param cells 列名到单元格文本的只读映射
 */
public record CsvRow(int rowNo, Map<String, String> cells) {

    public CsvRow {
        if (rowNo <= 0) {
            throw new IllegalArgumentException("rowNo 必须大于 0");
        }
        Objects.requireNonNull(cells, "cells 不能为空");
        Map<String, String> normalized = new LinkedHashMap<>(cells.size());
        for (Map.Entry<String, String> entry : cells.entrySet()) {
            if (entry.getKey() == null) {
                continue;
            }
            String key = normalizeHeader(entry.getKey());
            if (!key.isEmpty()) {
                String value = entry.getValue() == null ? "" : entry.getValue().trim();
                normalized.put(key, value);
            }
        }
        cells = Collections.unmodifiableMap(normalized);
    }

    /** 按候选列名依次查找非空文本（忽略前后空白与英文字母大小写），未找到或为空白返回 null。 */
    public String get(String... candidateHeaders) {
        if (candidateHeaders == null) {
            return null;
        }
        for (String candidate : candidateHeaders) {
            if (candidate == null) {
                continue;
            }
            String value = cells.get(normalizeHeader(candidate));
            if (value != null && !value.isEmpty()) {
                return value;
            }
        }
        return null;
    }

    static String normalizeHeader(String rawHeader) {
        return rawHeader == null ? "" : rawHeader.trim().toLowerCase(Locale.ROOT);
    }
}
