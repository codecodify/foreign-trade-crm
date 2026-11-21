package com.codecodify.crm.core.modules.customer.transfer.adapter.web.request;

import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 移除客户团队协作成员 HTTP 请求体。
 */
public record CustomerTeamRemoveRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId,

        @NotNull(message = "协作成员用户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long userId) {
}
