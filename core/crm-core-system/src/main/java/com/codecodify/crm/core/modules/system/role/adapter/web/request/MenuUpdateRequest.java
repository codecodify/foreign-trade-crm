package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.UpdateMenuCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 编辑菜单请求。 */
public record MenuUpdateRequest(
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long id,
        @JsonDeserialize(using = StrictIdDeserializer.class) Long parentId,
        @NotBlank @Size(max = 64) String name,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer type,
        @Size(max = 128) String perms,
        @Size(max = 255) String path,
        @Size(max = 64) String icon,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer sort,
        @NotNull @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer status) {

    public UpdateMenuCommand toCommand() {
        return new UpdateMenuCommand(id, parentId, name, type, perms, path, icon, sort, status);
    }
}
