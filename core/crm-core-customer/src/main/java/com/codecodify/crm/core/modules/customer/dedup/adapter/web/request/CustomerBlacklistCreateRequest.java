package com.codecodify.crm.core.modules.customer.dedup.adapter.web.request;

import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistCreateCommand;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 新增客户建档黑名单条目请求。
 */
public record CustomerBlacklistCreateRequest(
        @NotNull @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class) Integer matchType,
        @NotBlank @Size(max = 128) String matchValue,
        @Size(max = 255) String reason,
        @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class) Integer status) {

    public BlacklistCreateCommand toCommand() {
        return new BlacklistCreateCommand(matchType, matchValue, reason, status);
    }
}
