package com.codecodify.crm.core.modules.system.role.adapter.web.response;

import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;

/** 角色响应，ID 使用十进制字符串；dataScope 只读。 */
public record RoleResponse(String id, String code, String name, int dataScope, int sort, int status, String remark) {

    public static RoleResponse from(RoleView role) {
        return new RoleResponse(HttpIds.format(role.id()), role.code(), role.name(), role.dataScope(),
                role.sort(), role.status(), role.remark());
    }
}
