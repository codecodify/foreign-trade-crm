package com.codecodify.crm.core.modules.system.dept.adapter.web.request;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptCreateCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIdDeserializer;
import com.codecodify.crm.core.modules.system.support.web.binding.StrictIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

/** 创建部门请求；ID 字段同时接受十进制字符串与整数。 */
public record DeptCreateRequest(
        @NotBlank @Size(max = 64) String name,
        @NotNull @JsonDeserialize(using = StrictIdDeserializer.class) Long parentId,
        @JsonDeserialize(using = StrictIdDeserializer.class) Long leaderUserId,
        @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer sort,
        @JsonDeserialize(using = StrictIntegerDeserializer.class) Integer status) {

    /** 转换为应用命令。 */
    public DeptCreateCommand toCommand() {
        return new DeptCreateCommand(name, parentId, leaderUserId, sort, status);
    }
}
