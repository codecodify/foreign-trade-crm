package com.codecodify.crm.core.modules.system.permission.adapter.web.response;

import java.util.List;

/** 当前登录用户权限响应；权限串去重后按字典序排列。 */
public record LoginUserPermissionsResponse(List<String> permissions) {

    public LoginUserPermissionsResponse {
        permissions = List.copyOf(permissions);
    }
}
