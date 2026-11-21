package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 纯 Java 的有效权限组装助手：授予菜单的权限串仅在其自身与全部祖先目录/菜单
 * 均启用且未删除时生效。只依赖 Java 与应用 DTO，不访问仓储、端口或框架；
 * 与应用服务同包且包内可见，不对外公开。
 */
public final class MenuPermissionResolver {

    private MenuPermissionResolver() {
    }

    /**
     * 计算有效权限编码集合。
     *
     * @param grantedMenus 已授予且启用、未删除的菜单行（权限来源）
     * @param ancestorRows 补充查询到的上级目录/菜单行（含已禁用或已删除情况）
     */
    static Set<String> resolveEffectivePermissions(List<MenuRow> grantedMenus, List<MenuRow> ancestorRows) {
        if (grantedMenus == null || grantedMenus.isEmpty()) {
            return Set.of();
        }
        Map<Long, MenuRow> byId = new HashMap<>();
        for (MenuRow row : grantedMenus) {
            byId.put(row.id(), row);
        }
        if (ancestorRows != null) {
            for (MenuRow row : ancestorRows) {
                byId.putIfAbsent(row.id(), row);
            }
        }
        Set<String> permissions = new HashSet<>();
        for (MenuRow menu : grantedMenus) {
            if (menu.hasPerm() && ancestorsAllEnabled(menu, byId)) {
                permissions.add(menu.perms());
            }
        }
        return Set.copyOf(permissions);
    }

    /** 沿 parentId 上溯，全部祖先均在已知集中且启用才算有效；缺失（已删除）或禁用即失效。 */
    public static boolean ancestorsAllEnabled(MenuRow menu, Map<Long, MenuRow> byId) {
        long parentId = menu.parentId();
        Set<Long> visited = new HashSet<>();
        while (parentId != 0) {
            if (!visited.add(parentId)) {
                // 防御异常数据形成的环，避免死循环；环视为无效。
                return false;
            }
            MenuRow parent = byId.get(parentId);
            if (parent == null || !parent.enabled()) {
                return false;
            }
            parentId = parent.parentId();
        }
        return true;
    }
}
