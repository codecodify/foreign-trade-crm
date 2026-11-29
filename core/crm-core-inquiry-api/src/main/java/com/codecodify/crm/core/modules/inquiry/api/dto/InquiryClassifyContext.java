package com.codecodify.crm.core.modules.inquiry.api.dto;

/**
 * 询盘分级输入上下文（供 Core 规则分级器或 Pro AI 分级器评估询盘意向等级）。
 */
public record InquiryClassifyContext(
        String source,
        String subject,
        String content,
        String companyName,
        String contactName,
        String email,
        String mobile,
        String whatsapp,
        String website,
        String countryCode,
        Long productId,
        Long productCategoryId,
        Integer expectedQuantity) {
}
