package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 转移销售订单日常处理负责人（及可选业绩归属人）命令。
 */
public record OrderTransferCommand(
        long id,
        long targetOwnerUserId,
        boolean alsoTransferPerformance) {

    public OrderTransferCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("订单 id 必须大于 0");
        }
        if (targetOwnerUserId <= 0L) {
            throw new InvalidParameterException("targetOwnerUserId 必须大于 0");
        }
    }
}
