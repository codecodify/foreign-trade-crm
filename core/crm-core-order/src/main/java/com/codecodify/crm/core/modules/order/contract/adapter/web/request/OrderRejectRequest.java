package com.codecodify.crm.core.modules.order.contract.adapter.web.request;

import com.codecodify.crm.core.modules.order.support.web.binding.StrictOrderIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管或老板审批驳回销售订单 HTTP 请求体。
 */
public record OrderRejectRequest(
        @NotNull(message = "订单 ID 不能为空")
        @JsonDeserialize(using = StrictOrderIdDeserializer.class)
        Long id,

        @Size(max = 255, message = "驳回原因长度不能超过 255 个字符")
        String rejectReason) {
}
