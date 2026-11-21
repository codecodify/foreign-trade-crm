package com.codecodify.crm.core.modules.system.role.adapter.web.response;

import com.codecodify.crm.core.modules.system.role.application.dto.RoleDetail;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;

import java.util.List;

/** 角色详情响应：角色字段及当前已关联菜单 ID 与部门 ID（十进制字符串，按 ID 升序）。 */
public record RoleDetailResponse(String id, String code, String name, int dataScope, int sort, int status,
                                 String remark, List<String> menuIds, List<String> deptIds) {

    public static RoleDetailResponse from(RoleDetail detail) {
        List<String> menuIds = detail.menuIds().stream().sorted().map(HttpIds::format).toList();
        List<String> deptIds = detail.deptIds().stream().sorted().map(HttpIds::format).toList();
        return new RoleDetailResponse(HttpIds.format(detail.id()), detail.code(), detail.name(),
                detail.dataScope(), detail.sort(), detail.status(), detail.remark(), menuIds, deptIds);
    }
}
