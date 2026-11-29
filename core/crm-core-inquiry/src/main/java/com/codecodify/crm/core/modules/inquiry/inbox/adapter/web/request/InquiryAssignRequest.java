package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request;

import com.codecodify.crm.core.modules.inquiry.support.web.binding.StrictInquiryIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管分配或重新分配询盘负责人 HTTP 请求体。
 */
public record InquiryAssignRequest(
        @NotNull(message = "询盘 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long id,

        @NotNull(message = "目标负责人用户 ID 不能为空")
        @JsonDeserialize(using = StrictInquiryIdDeserializer.class)
        Long targetOwnerUserId) {
}
