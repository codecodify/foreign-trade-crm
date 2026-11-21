package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolPutBackCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 私海客户手动退回公海 HTTP 请求体。
 */
public record CustomerPoolPutBackRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId,

        @Size(max = 255, message = "退回原因长度不能超过 255 个字符")
        String reason) {

    public PoolPutBackCommand toCommand() {
        return new PoolPutBackCommand(customerId, reason);
    }
}
