package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 业务员登记首次回复 HTTP 请求体。
 */
public record InquiryReplyRequest(
        @NotNull(message = "询盘 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id) {
}
