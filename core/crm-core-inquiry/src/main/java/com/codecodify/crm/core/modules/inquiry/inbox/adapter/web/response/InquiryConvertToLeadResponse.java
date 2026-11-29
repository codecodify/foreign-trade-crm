package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response;

/**
 * 询盘一键转化为线索后的响应 DTO。
 */
public record InquiryConvertToLeadResponse(String inquiryId, String leadId) {

    public static InquiryConvertToLeadResponse of(long inquiryId, long leadId) {
        return new InquiryConvertToLeadResponse(
                Long.toString(inquiryId),
                Long.toString(leadId));
    }
}
