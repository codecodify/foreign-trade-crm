package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.support.web.binding.StrictLeadIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 标记线索为无效 HTTP 请求体。
 */
public record LeadDisqualifyRequest(
        @NotNull(message = "线索 ID 不能为空")
        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long id,

        @Size(max = 255, message = "无效原因长度不能超过 255 个字符")
        String disqualifyReason) {
}
