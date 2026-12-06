package com.codecodify.crm.core.modules.customer.profile.application.dto;

/**
 * 客户 CSV 导入单行字段校验或提交失败明细。
 */
public record CustomerCsvImportError(int rowNo, String field, String message) {
}
