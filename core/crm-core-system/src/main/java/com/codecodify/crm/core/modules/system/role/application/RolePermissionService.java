package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleMenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleScopeGrant;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 有效角色与权限加载服务：每次从数据库实时读取启用的角色、有效授权与启用菜单，
 * 并在内存中按“自身及全部上级均启用”计算有效权限集合。不跨请求缓存，角色或授权变更在下次加载时生效，
 * 同一次请求内复用认证过滤器构建的 {@link LoginUser}。
 */
@Service
@RequiredArgsConstructor
public class RolePermissionService {

    private final RoleQueryPort queries;
    private final RoleAssignmentPort assignment;

    /** 加载用户本次认证的有效角色编码与权限串集合。 */
    @Transactional(readOnly = true)
    public EffectivePermissions loadEffective(long userId) {
        List<RoleGrant> grants = queries.findEnabledRoleGrants(userId);
        if (grants.isEmpty()) {
            return new EffectivePermissions(Set.of(), Set.of());
        }
        Set<String> roleCodes = new LinkedHashSet<>();
        List<Long> roleIds = new ArrayList<>(grants.size());
        for (RoleGrant grant : grants) {
            roleCodes.add(grant.code());
            roleIds.add(grant.id());
        }
        Set<String> permissions = resolvePermissions(roleIds);
        return new EffectivePermissions(roleCodes, permissions);
    }

    /** 返回用户启用且有效授权的角色编码；无有效角色返回空集合。 */
    @Transactional(readOnly = true)
    public Set<String> getEnabledRoleCodes(long userId) {
        return queries.findEnabledRoleGrants(userId).stream()
                .map(RoleGrant::code)
                .collect(Collectors.toUnmodifiableSet());
    }

    /** 校验给定角色全部存在、启用且未删除；null/空集合无校验目标。 */
    @Transactional(readOnly = true)
    public void validateRolesExist(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return;
        }
        Set<Long> distinct = Set.copyOf(ids);
        if (!queries.findExistingEnabledRoleIds(distinct).containsAll(distinct)) {
            throw new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND);
        }
    }

    /** 按编码解析启用角色 ID；缺失或禁用抛业务异常。 */
    @Transactional(readOnly = true)
    public long requireEnabledRoleIdByCode(String code) {
        List<RoleGrant> grants = queries.findEnabledRoleGrantsByCode(code);
        if (grants.isEmpty()) {
            throw new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND);
        }
        return grants.getFirst().id();
    }

    /** 按编码幂等绑定角色到用户（用于管理员初始化等内部流程，非 HTTP 授权管理接口）。 */
    @Transactional
    public void bindRoleByCode(long userId, String roleCode, long operator, Instant now) {
        long roleId = requireEnabledRoleIdByCode(roleCode);
        assignment.assignUserRoleIfAbsent(userId, roleId, operator, now);
    }

    /** 锁定 BOSS 行。管理员初始化在创建或绑定用户之前调用，与角色管理写入使用同一把锁。 */
    public void lockBossRole() {
        if (queries.lockBossRoleForUpdate().isEmpty()) {
            throw new IllegalStateException("管理员初始化失败：缺少 BOSS 角色");
        }
    }

    /**
     * 在写事务内加锁查询用户启用角色与有效权限（不另开只读事务，避免阻塞当前事务）。
     */
    public EffectivePermissions loadEffectiveCurrent(long userId) {
        List<RoleGrant> grants = queries.lockEnabledRoleGrants(userId);
        if (grants.isEmpty()) {
            return new EffectivePermissions(Set.of(), Set.of());
        }
        Set<String> roleCodes = new LinkedHashSet<>();
        List<Long> roleIds = new ArrayList<>(grants.size());
        for (RoleGrant grant : grants) {
            roleCodes.add(grant.code());
            roleIds.add(grant.id());
        }
        List<MenuRow> granted = queries.lockGrantedMenuRows(roleIds);
        return new EffectivePermissions(roleCodes, MenuPermissionResolver.resolveEffectivePermissions(
                granted, collectAncestors(granted)));
    }

    /**
     * 校验新增菜单可作为授权目标：每个菜单存在、未删除且启用，且每一级祖先存在、未删除且启用。
     * 目录没有权限串，也要检查祖先。调用方应处于写事务。
     */
    public List<MenuRow> validateAssignableMenus(Collection<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return List.of();
        }
        List<Long> ids = List.copyOf(new LinkedHashSet<>(menuIds));
        List<MenuRow> targets = queries.lockMenuRowsByIds(ids);
        if (targets.size() != ids.size()) {
            throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
        }
        List<MenuRow> ancestors = collectAncestors(targets);
        Map<Long, MenuRow> byId = new HashMap<>();
        for (MenuRow row : targets) {
            byId.put(row.id(), row);
        }
        for (MenuRow row : ancestors) {
            byId.putIfAbsent(row.id(), row);
        }
        for (MenuRow menu : targets) {
            if (!menu.enabled() || !MenuPermissionResolver.ancestorsAllEnabled(menu, byId)) {
                throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
            }
        }
        return targets;
    }

    /** 计算一组菜单当前能授予的有效权限。禁用菜单本身不贡献权限串。调用方应处于写事务。 */
    public Set<String> effectivePermissionsOfMenus(Collection<Long> menuIds) {
        if (menuIds == null || menuIds.isEmpty()) {
            return Set.of();
        }
        List<MenuRow> enabled = queries.lockMenuRowsByIds(menuIds).stream()
                .filter(MenuRow::enabled)
                .toList();
        return MenuPermissionResolver.resolveEffectivePermissions(enabled, collectAncestors(enabled));
    }

    /** 计算单个角色当前能授予的有效权限串。调用方应处于写事务。 */
    public Set<String> effectivePermissionsOfRole(long roleId) {
        return effectivePermissionsOfMenus(queries.lockActiveMenuIds(roleId));
    }

    /**
     * 查询用户当前启用且实际授予指定功能权限串的角色（校验菜单自身及全部祖先目录/菜单均启用）。
     */
    @Transactional(readOnly = true)
    public List<RoleScopeGrant> findEffectiveRolesGranting(long userId, String permission) {
        if (permission == null || permission.isBlank()) {
            return List.of();
        }
        List<RoleScopeGrant> grants = queries.findEnabledRoleScopeGrants(userId);
        if (grants.isEmpty()) {
            return List.of();
        }
        List<Long> roleIds = grants.stream().map(RoleScopeGrant::id).toList();
        List<RoleMenuRow> granted = queries.findRoleGrantedMenuRows(roleIds);
        if (granted.isEmpty()) {
            return List.of();
        }
        Map<Long, MenuRow> byId = new HashMap<>();
        for (MenuRow row : queries.findAllMenuRows()) {
            byId.put(row.id(), row);
        }
        for (RoleMenuRow row : granted) {
            byId.putIfAbsent(row.id(), row.toMenuRow());
        }
        Set<Long> matchedRoleIds = new HashSet<>();
        for (RoleMenuRow row : granted) {
            MenuRow menu = row.toMenuRow();
            if (menu.hasPerm() && permission.equals(menu.perms())
                    && MenuPermissionResolver.ancestorsAllEnabled(menu, byId)) {
                matchedRoleIds.add(row.roleId());
            }
        }
        if (matchedRoleIds.isEmpty()) {
            return List.of();
        }
        return grants.stream().filter(g -> matchedRoleIds.contains(g.id())).toList();
    }

    /** 查询多个自定义范围角色关联的有效部门 ID 并集。 */
    @Transactional(readOnly = true)
    public Set<Long> findRoleDeptIds(Collection<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return Set.of();
        }
        return queries.findRoleDeptIdsByRoleIds(roleIds);
    }

    /** 组装有效权限：一次读出未删除菜单全集，交纯 Java 助手判定祖先链有效性，避免逐层循环查库。 */
    private Set<String> resolvePermissions(List<Long> roleIds) {
        List<MenuRow> granted = queries.findGrantedMenuRows(roleIds);
        if (granted.isEmpty()) {
            return Set.of();
        }
        return MenuPermissionResolver.resolveEffectivePermissions(granted, queries.findAllMenuRows());
    }

    /** 写事务内逐层加锁查全授予菜单的上级节点（含已禁用或已删除节点）。 */
    private List<MenuRow> collectAncestors(List<MenuRow> granted) {
        Map<Long, MenuRow> known = new HashMap<>();
        for (MenuRow menu : granted) {
            known.put(menu.id(), menu);
        }
        List<Long> frontier = new ArrayList<>();
        for (MenuRow menu : granted) {
            long parentId = menu.parentId();
            if (parentId != 0 && !known.containsKey(parentId)) {
                frontier.add(parentId);
            }
        }
        List<MenuRow> ancestors = new ArrayList<>();
        while (!frontier.isEmpty()) {
            List<MenuRow> rows = queries.lockMenuRowsByIds(frontier);
            List<Long> next = new ArrayList<>();
            for (MenuRow row : rows) {
                if (known.putIfAbsent(row.id(), row) == null) {
                    ancestors.add(row);
                    long parentId = row.parentId();
                    if (parentId != 0 && !known.containsKey(parentId)) {
                        next.add(parentId);
                    }
                }
            }
            frontier = next;
        }
        return ancestors;
    }
}
