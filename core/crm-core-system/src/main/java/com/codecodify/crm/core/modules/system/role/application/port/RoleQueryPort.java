package com.codecodify.crm.core.modules.system.role.application.port;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;

import java.util.Collection;
import java.util.List;
import java.util.Set;

/**
 * 角色与权限的只读查询契约；由持久化适配器实现。所有查询均过滤逻辑删除，
 * 授权/禁用/删除的变更在下一次加载时反映，不跨请求缓存。仅返回应用 DTO 投影。
 */
public interface RoleQueryPort {

    /** 用户启用且有效授权的角色授予（角色 ID、编码）；无有效角色返回空列表。 */
    List<RoleGrant> findEnabledRoleGrants(long userId);

    /** 按编码查询启用且未删除的角色授予；用于种子绑定 BOSS 等内部编排，无匹配返回空列表。 */
    List<RoleGrant> findEnabledRoleGrantsByCode(String code);

    /** 给定角色通过有效授权关联到的、启用且未删除的菜单行（含目录/菜单/按钮）。 */
    List<MenuRow> findGrantedMenuRows(Collection<Long> roleIds);

    /** 按 ID 查询未删除菜单行（含禁用），供祖先链有效性判断；空集合返回空列表。 */
    List<MenuRow> findMenuRowsByIds(Collection<Long> ids);

    /** 返回给定 ID 中存在、启用且未删除的角色 ID 子集；空集合返回空集合。 */
    Set<Long> findExistingEnabledRoleIds(Collection<Long> ids);

    /** 是否存在给定编码、启用且未删除的角色。 */
    boolean existsEnabledRoleByCode(String code);

    /** 是否存在未删除的同一用户-角色授权。 */
    boolean existsUserRole(long userId, long roleId);
}
