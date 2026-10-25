package com.codecodify.crm.core.modules.system.dept.adapter.web.response;

import com.codecodify.crm.core.modules.system.dept.adapter.web.binding.DeptHttpIds;
import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;

import java.time.Instant;

/** 部门详情响应，ID 使用十进制字符串。 */
public record DeptResponse(
        String id, String parentId, String name, String leaderUserId,
        int sort, int status, Instant createTime) {

    /** 应用视图转响应。 */
    public static DeptResponse from(DeptView dept) {
        return new DeptResponse(
                DeptHttpIds.format(dept.id()), DeptHttpIds.format(dept.parentId()), dept.name(),
                DeptHttpIds.format(dept.leaderUserId()),
                dept.sort(), dept.status(), dept.createTime());
    }
}
