package com.codecodify.crm.core.modules.system.role.application.dto;

/**
 * 菜单（权限）事实行：仅承载权限加载需要的字段。{@code perms} 对目录为空；
 * {@code status} 0 启用、1 禁用。纯 Java 查询投影，不携带 ORM 或框架类型。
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
