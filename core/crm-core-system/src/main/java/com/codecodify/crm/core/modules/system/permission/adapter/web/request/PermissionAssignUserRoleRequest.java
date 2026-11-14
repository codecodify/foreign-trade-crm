package com.codecodify.crm.core.modules.system.permission.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.AssignUserRoleCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictPositiveIdSetDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.Set;

/** 用户角色分配请求；roleIds 为保存后的完整集合，expectedRoleIds 为读取时的旧集合。 */
public record PermissionAssignUserRoleRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long userId,
        @NotNull @JsonDeserialize(using = StrictPositiveIdSetDeserializer.class) Set<Long> expectedRoleIds,
        @NotNull @JsonDeserialize(using = StrictPositiveIdSetDeserializer.class) Set<Long> roleIds) {

    public AssignUserRoleCommand toCommand() {
        return new AssignUserRoleCommand(userId, expectedRoleIds, roleIds);
    }
}
