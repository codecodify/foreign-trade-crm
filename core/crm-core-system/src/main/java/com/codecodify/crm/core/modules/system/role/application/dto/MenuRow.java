package com.codecodify.crm.core.modules.system.role.application.dto;

/**
 * 菜单权限加载用的精简行对象。{@code perms} 对目录为空；{@code status} 0 启用、1 禁用。
 */
public record MenuRow(long id, long parentId, int type, String perms, int status) {

    /** 是否携带可授予的权限串（菜单与按钮）。 */
    public boolean hasPerm() {
        return perms != null && !perms.isBlank();
    }

    /** 是否启用。 */
    public boolean enabled() {
        return status == 0;
    }
}
