package com.codecodify.crm.core.modules.customer.transfer.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 主管合并重复客户命令（将 sourceCustomerId 合并入保留主客户 targetCustomerId，不可逆）。
 */
public record CustomerMergeCommand(
        long sourceCustomerId,
        long targetCustomerId,
        String reason) {

    public CustomerMergeCommand {
        if (sourceCustomerId <= 0L) {
            throw new InvalidParameterException("sourceCustomerId 必须为正整数");
        }
        if (targetCustomerId <= 0L) {
            throw new InvalidParameterException("targetCustomerId 必须为正整数");
        }
        if (reason != null) {
            reason = reason.trim();
            if (reason.isEmpty()) {
                reason = null;
            } else if (reason.length() > 255) {
                throw new InvalidParameterException("合并原因长度不能超过 255 个字符");
            }
        }
    }
}
