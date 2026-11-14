package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 编辑角色请求；编码与数据范围不在本接口修改。 */
public record RoleUpdateRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long id,
        @NotBlank String name,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer sort,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer status,
        @Size(max = 500) String remark) {

    public UpdateRoleCommand toCommand() {
        return new UpdateRoleCommand(id, name, sort, status, remark);
    }
}
