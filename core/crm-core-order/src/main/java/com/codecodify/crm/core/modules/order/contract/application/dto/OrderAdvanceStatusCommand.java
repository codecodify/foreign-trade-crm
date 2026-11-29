package com.codecodify.crm.core.modules.order.contract.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 推进销售订单业务履约状态命令。
 */
public record OrderAdvanceStatusCommand(
        long id,
        String targetFulfillmentStatus) {

    public OrderAdvanceStatusCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("订单 id 必须大于 0");
        }
        if (targetFulfillmentStatus == null || targetFulfillmentStatus.isBlank()) {
            throw new InvalidParameterException("targetFulfillmentStatus 不能为空");
        }
    }
}
