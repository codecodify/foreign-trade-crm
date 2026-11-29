package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 标记忽略垃圾或推销询盘 HTTP 请求体。
 */
public record InquiryIgnoreRequest(
        @NotNull(message = "询盘 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @Size(max = 255, message = "忽略原因长度不能超过 255 个字符")
        String ignoreReason) {
}
