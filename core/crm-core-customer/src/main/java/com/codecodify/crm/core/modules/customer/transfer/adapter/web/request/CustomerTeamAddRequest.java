package com.codecodify.crm.core.modules.customer.transfer.adapter.web.request;

import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIntegerDeserializer;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.TeamMemberAddCommand;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 添加或更新客户团队协作成员 HTTP 请求体。
 */
public record CustomerTeamAddRequest(
        @NotNull(message = "客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long customerId,

        @NotNull(message = "协作成员用户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long userId,

        @NotNull(message = "协作权限级别不能为空")
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class)
        Integer permissionLevel) {

    public TeamMemberAddCommand toCommand() {
        return new TeamMemberAddCommand(customerId, userId, permissionLevel);
    }
}
