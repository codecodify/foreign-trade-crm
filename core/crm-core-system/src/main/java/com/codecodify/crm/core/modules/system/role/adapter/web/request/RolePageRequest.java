package com.codecodify.crm.core.modules.system.role.adapter.web.request;

import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;

/** 角色分页查询请求，字段均可选。 */
public record RolePageRequest(Integer pageNo, Integer pageSize, Integer status, String keyword) {

    public RolePageQuery toQuery() {
        return new RolePageQuery(
                pageNo == null ? RolePageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? RolePageQuery.DEFAULT_PAGE_SIZE : pageSize,
                status, keyword);
    }
}
