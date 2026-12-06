package com.codecodify.crm.core.modules.customer.profile.application.dto;

/**
 * 客户 CSV 导入单行结构化数据。
 */
public record CustomerCsvImportRowData(
        int rowNo,
        String name,
        String website,
        String countryCode,
        String level,
        String source,
        String tags,
        String remark,
        String contactName,
        String contactTitle,
        String contactEmail,
        String contactMobile,
        String contactWhatsapp) {
}
