package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 启用/禁用用户请求；禁用与吊销会话在同一事务内完成。 */
public record UserStatusRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long id,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer status) {
}
