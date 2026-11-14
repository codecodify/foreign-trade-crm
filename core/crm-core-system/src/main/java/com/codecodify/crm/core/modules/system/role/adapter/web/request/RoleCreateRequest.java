package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 新建角色请求；编码创建后固定。 */
public record RoleCreateRequest(
        @NotBlank @Size(max = 64) String code,
        @NotBlank String name,
        @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer sort,
        @Size(max = 500) String remark) {

    public CreateRoleCommand toCommand() {
        return new CreateRoleCommand(code, name, sort, remark);
    }
}
