package com.codecodify.crm.core.modules.customer.pool.adapter.web.request;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolAssignCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管/老板分配公海客户 HTTP 请求体。
 */
public record CustomerPoolAssignRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId,

        @NotNull(message = "目标负责人 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long targetOwnerUserId,

        @Size(max = 255, message = "分配原因长度不能超过 255 个字符")
        String reason) {

    public PoolAssignCommand toCommand() {
        return new PoolAssignCommand(customerId, targetOwnerUserId, reason);
    }
}
