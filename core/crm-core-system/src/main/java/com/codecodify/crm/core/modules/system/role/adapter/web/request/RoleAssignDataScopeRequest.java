package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.AssignDataScopeCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictPositiveIdSetDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.util.Set;

/** 角色数据范围分配请求。 */
public record RoleAssignDataScopeRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long roleId,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer dataScope,
        @JsonDeserialize(using = StrictPositiveIdSetDeserializer.class) Set<Long> deptIds) {

    public AssignDataScopeCommand toCommand() {
        return new AssignDataScopeCommand(roleId, dataScope, deptIds);
    }
}
