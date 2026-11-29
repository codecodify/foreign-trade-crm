package com.codecodify.crm.core.modules.lead.lead.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 一键将线索转化为私海客户命令（允许在转化时对目标客户名称、等级、阶段与标签进行补充）。
 */
public record LeadTransformCommand(
        long leadId,
        String customerName,
        String level,
        String stage,
        String tags) {

    public LeadTransformCommand {
        if (leadId <= 0L) {
            throw new InvalidParameterException("leadId 必须大于 0");
        }
    }
}
