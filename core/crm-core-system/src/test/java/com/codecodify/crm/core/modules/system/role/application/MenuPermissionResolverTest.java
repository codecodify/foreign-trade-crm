package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/** 有效权限组装：仅自身与全部祖先均启用时权限串才生效；与包内助手同包以验证包内可见性。 */
class MenuPermissionResolverTest {

    private static MenuRow menu(long id, long parentId, int type, String perms, int status) {
        return new MenuRow(id, parentId, type, perms, status);
    }

    @Test
    void collectsPermsWhenMenuAndAllAncestorsAreEnabled() {
        List<MenuRow> granted = List.of(
                menu(1, 0, 1, null, 0),          // 目录 系统管理
                menu(2, 1, 2, "system:user:query", 0),
                menu(3, 2, 3, "system:user:create", 0));
        List<MenuRow> ancestors = List.of(menu(1, 0, 1, null, 0), menu(2, 1, 2, "system:user:query", 0));
        assertThat(MenuPermissionResolver.resolveEffectivePermissions(granted, ancestors))
                .containsExactlyInAnyOrder("system:user:query", "system:user:create");
    }

    @Test
    void disabledAncestorInvalidatesDescendantPerms() {
        List<MenuRow> granted = List.of(menu(2, 1, 2, "system:user:query", 0),
                menu(3, 2, 3, "system:user:create", 0));
        // 目录 1 被禁用：2 与 3 的权限均失效。
        List<MenuRow> ancestors = List.of(menu(1, 0, 1, null, 1), menu(2, 1, 2, "system:user:query", 0));
        assertThat(MenuPermissionResolver.resolveEffectivePermissions(granted, ancestors)).isEmpty();
    }

    @Test
    void logicallyDeletedAncestorMissingFromFactsInvalidatesPerms() {
        List<MenuRow> granted = List.of(menu(2, 1, 2, "system:user:query", 0));
        // 父节点 1 已删除，未出现在上级菜单列表中：权限链断裂。
        assertThat(MenuPermissionResolver.resolveEffectivePermissions(granted, List.of())).isEmpty();
    }

    @Test
    void directoriesWithoutPermsAreSkippedAndDoNotBreakSiblings() {
        List<MenuRow> granted = List.of(menu(1, 0, 1, null, 0),
                menu(7, 1, 2, "system:dept:query", 0));
        List<MenuRow> ancestors = List.of(menu(1, 0, 1, null, 0));
        assertThat(MenuPermissionResolver.resolveEffectivePermissions(granted, ancestors))
                .containsExactly("system:dept:query");
    }

    @Test
    void emptyGrantedYieldsNoPermissions() {
        assertThat(MenuPermissionResolver.resolveEffectivePermissions(List.of(), List.of())).isEmpty();
    }
}
