package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictPositiveIdSetDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.Set;

/** 角色菜单分配请求；menuIds 为保存后的完整集合，expectedMenuIds 为读取时的旧集合。 */
public record RoleAssignMenuRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long roleId,
        @NotNull @JsonDeserialize(using = StrictPositiveIdSetDeserializer.class) Set<Long> expectedMenuIds,
        @NotNull @JsonDeserialize(using = StrictPositiveIdSetDeserializer.class) Set<Long> menuIds) {

    public AssignMenuCommand toCommand() {
        return new AssignMenuCommand(roleId, expectedMenuIds, menuIds);
    }
}
