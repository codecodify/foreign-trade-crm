package com.codecodify.crm.core.modules.system.dept.adapter.web.response;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptView;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;

import java.time.Instant;

/** 部门详情响应，ID 使用十进制字符串。 */
public record DeptResponse(
        String id, String parentId, String name, String leaderUserId,
        int sort, int status, Instant createTime) {

    /** 应用视图转响应。 */
    public static DeptResponse from(DeptView dept) {
        return new DeptResponse(
                HttpIds.format(dept.id()), HttpIds.format(dept.parentId()), dept.name(),
                HttpIds.format(dept.leaderUserId()),
                dept.sort(), dept.status(), dept.createTime());
    }
}
