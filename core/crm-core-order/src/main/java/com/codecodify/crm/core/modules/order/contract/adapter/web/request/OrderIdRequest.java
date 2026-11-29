package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 销售订单单主键动作 HTTP 请求体（提交、审批通过、撤回、确认锁定）。
 */
public record OrderIdRequest(
        @NotNull(message = "订单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long id) {
}
