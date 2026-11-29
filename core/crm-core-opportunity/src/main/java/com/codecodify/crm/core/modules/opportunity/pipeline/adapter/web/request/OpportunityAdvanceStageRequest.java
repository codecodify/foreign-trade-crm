package com.codecodify.crm.core.modules.opportunity.pipeline.adapter.web.request;

import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityAdvanceStageCommand;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIdDeserializer;
import com.codecodify.crm.core.modules.opportunity.support.web.binding.StrictOpportunityIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 推进或结束商机阶段 HTTP 请求体。
 */
public record OpportunityAdvanceStageRequest(
        @NotNull(message = "商机 ID 不能为空")
        @JsonDeserialize(using = StrictOpportunityIdDeserializer.class)
        Long id,

        @NotBlank(message = "目标商机阶段不能为空")
        @Size(max = 32, message = "商机阶段长度不能超过 32 个字符")
        String targetStage,

        @JsonDeserialize(using = StrictOpportunityIntegerDeserializer.class)
        Integer winRate,

        @Size(max = 255, message = "输单或无效原因长度不能超过 255 个字符")
        String loseReason) {

    public OpportunityAdvanceStageCommand toCommand() {
        return new OpportunityAdvanceStageCommand(id, targetStage, winRate, loseReason);
    }
}
