package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserIdDeserializer;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserIntegerDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 启用/禁用用户请求；禁用与吊销会话在同一事务内完成。 */
public record UserStatusRequest(
        @NotNull @JsonDeserialize(using = UserIdDeserializer.class) Long id,
        @NotNull @JsonDeserialize(using = UserIntegerDeserializer.class) Integer status) {
}
