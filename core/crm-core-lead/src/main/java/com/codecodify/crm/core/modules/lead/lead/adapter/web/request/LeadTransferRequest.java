package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.support.web.binding.StrictLeadIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 转移线索负责人 HTTP 请求体。
 */
public record LeadTransferRequest(
        @NotNull(message = "线索 ID 不能为空")
        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long id,

        @NotNull(message = "目标负责人用户 ID 不能为空")
        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long targetOwnerUserId) {
}
