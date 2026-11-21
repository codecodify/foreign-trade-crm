package com.codecodify.crm.core.modules.customer.transfer.adapter.web.request;

import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import com.codecodify.crm.core.modules.customer.transfer.application.dto.CustomerMergeCommand;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 主管合并重复客户 HTTP 请求体。
 */
public record CustomerMergeRequest(
        @NotNull(message = "被合并源客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long sourceCustomerId,

        @NotNull(message = "保留主客户 ID 不能为空")
        @JsonDeserialize(using = StrictCustomerIdDeserializer.class)
        Long targetCustomerId,

        @Size(max = 255, message = "合并原因长度不能超过 255 个字符")
        String reason) {

    public CustomerMergeCommand toCommand() {
        return new CustomerMergeCommand(sourceCustomerId, targetCustomerId, reason);
    }
}
