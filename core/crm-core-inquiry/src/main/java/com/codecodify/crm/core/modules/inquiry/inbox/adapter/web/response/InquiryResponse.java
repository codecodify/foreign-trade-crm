package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response;

import com.codecodify.crm.core.modules.inquiry.inbox.application.dto.InquiryView;

import java.time.Instant;

/**
 * 外贸询盘详情与列表条目响应 DTO。
 */
public record InquiryResponse(
        String id,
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
        String productId,
        String productCategoryId,
        Integer expectedQuantity,
        String grade,
        String gradeReason,
        int status,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        String assignRule,
        Instant assignTime,
        Instant slaDeadlineTime,
        Instant firstReplyAt,
        String leadId,
        String customerId,
        Instant convertTime,
        String ignoreReason,
        Instant createTime) {

    public static InquiryResponse from(InquiryView view) {
        return new InquiryResponse(
                Long.toString(view.id()),
                view.source(),
                view.subject(),
                view.content(),
                view.companyName(),
                view.contactName(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.website(),
                view.countryCode(),
                view.productId() == null ? null : Long.toString(view.productId()),
                view.productCategoryId() == null ? null : Long.toString(view.productCategoryId()),
                view.expectedQuantity(),
                view.grade(),
                view.gradeReason(),
                view.status(),
                view.ownerUserId() == null ? null : Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.assignRule(),
                view.assignTime(),
                view.slaDeadlineTime(),
                view.firstReplyAt(),
                view.leadId() == null ? null : Long.toString(view.leadId()),
                view.customerId() == null ? null : Long.toString(view.customerId()),
                view.convertTime(),
                view.ignoreReason(),
                view.createTime());
    }
}
