package com.codecodify.crm.core.modules.system.role.application.dto;

/** 角色与已启用菜单的关联明细，供按角色隔离计算数据范围时使用。 */
public record RoleMenuRow(long roleId, long id, long parentId, int type, String perms, int status) {

    /** 转换为纯菜单行视图。 */
    public MenuRow toMenuRow() {
        return new MenuRow(id, parentId, type, perms, status);
    }
}
