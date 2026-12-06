package com.codecodify.crm.core.modules.lead.lead.application.dto;

/**
 * 线索 CSV 导入单行字段校验或提交失败明细。
 */
public record LeadCsvImportError(int rowNo, String field, String message) {
}
