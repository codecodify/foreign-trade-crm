package com.codecodify.crm.core.modules.inquiry.api.dto;

import java.time.Instant;

/**
 * 跨模块外贸询盘只读视图 DTO。
 */
public record InquiryDto(
        long id,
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
        Integer expectedQuantity,
        String grade,
        String gradeReason,
        int status,
        Long ownerUserId,
        Long deptId,
        String assignRule,
        Instant assignTime,
        Instant slaDeadlineTime,
        Instant firstReplyAt,
        Long leadId,
        Long customerId,
        Instant convertTime,
        String ignoreReason,
        Instant createTime) {
}
