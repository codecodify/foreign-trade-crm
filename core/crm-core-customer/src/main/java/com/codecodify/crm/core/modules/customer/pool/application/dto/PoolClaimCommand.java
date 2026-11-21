package com.codecodify.crm.core.modules.customer.pool.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 业务员领取公海客户命令。
 */
public record PoolClaimCommand(long customerId) {

    public PoolClaimCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
    }
}
