package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformCommand;
import com.codecodify.crm.core.modules.lead.support.web.binding.StrictLeadIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 一键将线索转化为私海客户 HTTP 请求体。
 */
public record LeadTransformRequest(
        @NotNull(message = "线索 ID 不能为空")
        @JsonDeserialize(using = StrictLeadIdDeserializer.class)
        Long leadId,

        @Size(max = 255, message = "转化客户名称长度不能超过 255 个字符")
        String customerName,

        @Size(max = 8, message = "客户等级长度不能超过 8 个字符")
        String level,

        @Size(max = 32, message = "客户阶段长度不能超过 32 个字符")
        String stage,

        @Size(max = 500, message = "客户标签长度不能超过 500 个字符")
        String tags) {

    public LeadTransformCommand toCommand() {
        return new LeadTransformCommand(leadId, customerName, level, stage, tags);
    }
}
