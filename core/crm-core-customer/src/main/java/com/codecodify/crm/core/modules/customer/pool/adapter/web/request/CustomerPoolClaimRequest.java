package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolClaimCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 业务员领取公海客户 HTTP 请求体。
 */
public record CustomerPoolClaimRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId) {

    public PoolClaimCommand toCommand() {
        return new PoolClaimCommand(customerId);
    }
}
