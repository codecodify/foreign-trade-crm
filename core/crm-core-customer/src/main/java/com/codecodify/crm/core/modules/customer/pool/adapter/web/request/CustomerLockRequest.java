package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 锁定或解锁私海客户 HTTP 请求体。
 */
public record CustomerLockRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId) {
}
