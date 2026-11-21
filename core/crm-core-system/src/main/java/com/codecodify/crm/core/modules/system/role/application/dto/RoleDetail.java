package com.codecodify.crm.core.modules.system.role.application.dto;

import java.util.Set;

/** 角色详情：角色字段及当前已关联（未逻辑删除）的菜单 ID 与自定义部门 ID 集合，按 ID 升序。 */
public record RoleDetail(long id, String code, String name, int dataScope, int sort, int status,
                         String remark, Set<Long> menuIds, Set<Long> deptIds) {

    public RoleDetail {
        menuIds = menuIds == null ? Set.of() : Set.copyOf(menuIds);
        deptIds = deptIds == null ? Set.of() : Set.copyOf(deptIds);
    }
}
