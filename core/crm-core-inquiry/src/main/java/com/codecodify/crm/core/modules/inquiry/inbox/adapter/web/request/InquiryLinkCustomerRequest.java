package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 将询盘关联到已有私海客户 HTTP 请求体。
 */
public record InquiryLinkCustomerRequest(
        @NotNull(message = "询盘 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @NotNull(message = "关联客户 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long customerId) {
}
