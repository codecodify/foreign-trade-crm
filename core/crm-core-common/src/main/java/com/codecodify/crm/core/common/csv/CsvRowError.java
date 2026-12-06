package com.codecodify.crm.core.common.csv;

/**
 * CSV 导入单行字段校验错误明细。
 *
 * @param rowNo   从 1 开始的数据行号（不含表头行）
 * @param field   出错列名或字段标识
 * @param message 错误说明
 */
public record CsvRowError(int rowNo, String field, String message) {
}
