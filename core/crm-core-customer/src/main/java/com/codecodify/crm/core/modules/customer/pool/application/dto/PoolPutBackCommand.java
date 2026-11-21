package com.codecodify.crm.core.modules.customer.pool.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 将私海客户手动退回公海命令。
 */
public record PoolPutBackCommand(
        long customerId,
        String reason) {

    public PoolPutBackCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        if (reason != null) {
            reason = reason.trim();
            if (reason.isEmpty()) {
                reason = null;
            } else if (reason.length() > 255) {
                throw new InvalidParameterException("退回公海原因长度不能超过 255 个字符");
            }
        }
    }
}
