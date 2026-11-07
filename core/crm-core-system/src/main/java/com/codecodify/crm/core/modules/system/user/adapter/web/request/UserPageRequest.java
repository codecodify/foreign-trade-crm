package com.codecodify.crm.core.modules.system.user.adapter.web.request;

import com.codecodify.crm.core.modules.system.user.application.dto.UserPageQuery;
import com.codecodify.crm.core.modules.system.user.adapter.web.binding.UserHttpIds;

/** 用户分页查询请求，字段均可选；deptId 使用与详情一致的严格十进制解析。 */
public record UserPageRequest(Integer pageNo, Integer pageSize, String deptId, Integer status, String keyword) {

    /** 转换为应用查询条件。 */
    public UserPageQuery toQuery() {
        Long parsedDeptId = deptId == null ? null : UserHttpIds.parseText(deptId, "deptId");
        return new UserPageQuery(
                pageNo == null ? UserPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? UserPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                parsedDeptId, status, keyword);
    }
}
