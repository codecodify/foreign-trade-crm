package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderTransferCommand;
import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 转移销售订单负责人 HTTP 请求体。
 */
public record OrderTransferRequest(
        @NotNull(message = "订单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long id,

        @NotNull(message = "目标负责人用户 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long targetOwnerUserId,

        Boolean alsoTransferPerformance) {

    public OrderTransferCommand toCommand() {
        return new OrderTransferCommand(
                id,
                targetOwnerUserId,
                Boolean.TRUE.equals(alsoTransferPerformance));
    }
}
