package com.codecodify.crm.core.modules.lead.lead.application.dto;

/**
 * 线索 CSV 导入单行结构化数据。
 */
public record LeadCsvImportRowData(
        int rowNo,
        String name,
        String contactName,
        String contactTitle,
        String contactEmail,
        String contactMobile,
        String contactWhatsapp,
        String website,
        String countryCode,
        String source,
        String productInterest,
        String remark) {
}
