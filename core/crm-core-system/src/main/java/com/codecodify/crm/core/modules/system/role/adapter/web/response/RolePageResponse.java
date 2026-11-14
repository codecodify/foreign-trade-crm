package com.codecodify.crm.core.modules.system.role.adapter.web.response;

import java.util.List;

/** 角色分页响应；list 为当前页不可变列表。 */
public record RolePageResponse(long total, List<RoleResponse> list) {

    public RolePageResponse {
        list = List.copyOf(list);
    }
}
