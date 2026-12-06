package com.codecodify.crm.core.modules.product.catalog.application.dto;

/**
 * 产品 CSV 导入单行字段校验或提交失败明细。
 */
public record ProductCsvImportError(int rowNo, String field, String message) {
}
