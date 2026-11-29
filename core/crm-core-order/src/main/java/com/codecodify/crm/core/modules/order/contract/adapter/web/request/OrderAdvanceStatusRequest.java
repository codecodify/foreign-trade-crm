package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.contract.application.dto.OrderAdvanceStatusCommand;
import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 推进销售订单业务履约状态 HTTP 请求体。
 */
public record OrderAdvanceStatusRequest(
        @NotNull(message = "订单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long id,

        @NotBlank(message = "目标履约状态不能为空")
        String targetFulfillmentStatus) {

    public OrderAdvanceStatusCommand toCommand() {
        return new OrderAdvanceStatusCommand(id, targetFulfillmentStatus);
    }
}
