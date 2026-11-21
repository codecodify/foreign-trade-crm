package com.codecodify.crm.core.modules.customer.dedup.adapter.web.request;

import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIdDeserializer;
import com.codecodify.crm.core.modules.customer.support.web.binding.StrictCustomerIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 启用或停用建档黑名单条目请求。
 */
public record CustomerBlacklistStatusRequest(
        @NotNull @JsonDeserialize(using = StrictCustomerIdDeserializer.class) Long id,
        @NotNull @JsonDeserialize(using = StrictCustomerIntegerDeserializer.class) Integer status) {
}
