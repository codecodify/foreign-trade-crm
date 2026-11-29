package com.codecodify.crm.core.modules.opportunity.pipeline.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 推进或结束商机阶段命令。
 */
public record OpportunityAdvanceStageCommand(
        long id,
        String targetStage,
        Integer winRate,
        String loseReason) {

    public OpportunityAdvanceStageCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        if (targetStage == null || targetStage.isBlank()) {
            throw new InvalidParameterException("targetStage 不能为空");
        }
    }
}
