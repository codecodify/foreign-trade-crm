package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.support.web.binding.StrictLeadIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管恢复无效线索 HTTP 请求体。
 */
public record LeadReopenRequest(
        @NotNull(message = "线索 ID 不能为空")
        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long id) {
}
