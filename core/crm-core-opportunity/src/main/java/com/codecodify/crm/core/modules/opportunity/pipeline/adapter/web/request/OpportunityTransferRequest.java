package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 转移商机负责人 HTTP 请求体。
 */
public record OpportunityTransferRequest(
        @NotNull(message = "商机 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long id,

        @NotNull(message = "目标负责人用户 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long targetOwnerUserId) {
}
