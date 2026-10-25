package com.codecodify.crm.core.modules.system.dept.adapter.web.request;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptListQuery;

/** 部门列表查询请求，字段均可选。 */
public record DeptListRequest(String name, Integer status) {

    /** 转换为应用查询条件。 */
    public DeptListQuery toQuery() {
        return new DeptListQuery(name, status);
    }
}
