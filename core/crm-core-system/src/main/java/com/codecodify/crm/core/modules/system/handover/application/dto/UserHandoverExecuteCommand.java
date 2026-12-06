package com.codecodify.crm.core.modules.system.handover.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 执行员工离职一键交接命令。
 */
public record UserHandoverExecuteCommand(
        long fromUserId,
        long targetUserId,
        String customerStrategy,
        boolean disableSourceUser,
        String reason) {

    public UserHandoverExecuteCommand {
        if (fromUserId <= 0L) {
            throw new InvalidParameterException("fromUserId 必须大于 0");
        }
        if (targetUserId <= 0L) {
            throw new InvalidParameterException("targetUserId 必须大于 0");
        }
        customerStrategy = (customerStrategy == null || customerStrategy.isBlank())
                ? "TRANSFER_TO_USER"
                : customerStrategy.trim().toUpperCase(Locale.ROOT);
        reason = (reason == null || reason.isBlank()) ? "员工离职工作交接" : reason.trim();
    }
}
