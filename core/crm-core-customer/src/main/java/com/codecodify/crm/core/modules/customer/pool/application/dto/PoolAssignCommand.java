package com.codecodify.crm.core.modules.customer.pool.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 主管/老板将公海客户分配给指定员工命令。
 */
public record PoolAssignCommand(
        long customerId,
        long targetOwnerUserId,
        String reason) {

    public PoolAssignCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须为正整数");
        }
        if (reason != null) {
            reason = reason.trim();
            if (reason.isEmpty()) {
                reason = null;
            } else if (reason.length() > 255) {
                throw new InvalidParameterException("分配原因长度不能超过 255 个字符");
            }
        }
    }
}
