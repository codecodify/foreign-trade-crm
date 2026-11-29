package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import java.time.Instant;

/**
 * 外贸询盘只读视图。
 */
public record InquiryView(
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
        String ownerUserName,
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

    public InquiryView withOwnerUserName(String resolvedOwnerName) {
        return new InquiryView(
                id,
                source,
                subject,
                content,
                companyName,
                contactName,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                productId,
                productCategoryId,
                expectedQuantity,
                grade,
                gradeReason,
                status,
                ownerUserId,
                resolvedOwnerName,
                deptId,
                assignRule,
                assignTime,
                slaDeadlineTime,
                firstReplyAt,
                leadId,
                customerId,
                convertTime,
                ignoreReason,
                createTime);
    }
}
