package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管重新打开已输单或已无效商机 HTTP 请求体。
 */
public record OpportunityReopenRequest(
        @NotNull(message = "商机 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long id) {
}
