package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 人工调整询盘分级 HTTP 请求体。
 */
public record InquiryClassifyRequest(
        @NotNull(message = "询盘 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @NotBlank(message = "询盘分级不能为空")
        String grade,

        @Size(max = 500, message = "分级原因长度不能超过 500 个字符")
        String gradeReason) {
}
