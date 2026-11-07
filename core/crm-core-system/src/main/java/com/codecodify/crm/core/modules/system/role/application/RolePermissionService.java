package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleGrant;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 有效角色与权限加载：每次从最新持久化数据读取启用角色、有效授权、启用菜单，
 * 并在内存中按“自身与全部祖先均启用”组装权限串。不跨请求缓存，授权/禁用/删除
 * 的变更在下次加载时反映。同次请求的快照由调用方（认证过滤器）构造后复用。
 */
@Service
public class RolePermissionService {

    private final RoleQueryPort queries;
    private final RoleAssignmentPort assignment;

    public RolePermissionService(RoleQueryPort queries, RoleAssignmentPort assignment) {
        this.queries = queries;
        this.assignment = assignment;
    }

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
        List<RoleGrant> grants = queries.findEnabledRoleGrants(userId);
        Set<String> codes = new LinkedHashSet<>();
        for (RoleGrant grant : grants) {
            codes.add(grant.code());
        }
        return Set.copyOf(codes);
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

    /** 按编码幂等绑定角色到用户；用于种子/内部编排，非 HTTP 授权管理端点。 */
    @Transactional
    public void bindRoleByCode(long userId, String roleCode, long operator, Instant now) {
        long roleId = requireEnabledRoleIdByCode(roleCode);
        assignment.assignUserRoleIfAbsent(userId, roleId, operator, now);
    }

    /** 组装有效权限：授予菜单 + 迭代补齐的祖先行，交纯 Java 助手判定祖先链有效性。 */
    private Set<String> resolvePermissions(List<Long> roleIds) {
        List<MenuRow> granted = queries.findGrantedMenuRows(roleIds);
        List<MenuRow> ancestors = collectAncestors(granted);
        return MenuPermissionResolver.resolveEffectivePermissions(granted, ancestors);
    }

    /** 自上而下的有界迭代：补齐授予菜单的全部非授予祖先行（含禁用/删除事实）。 */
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
            List<MenuRow> rows = queries.findMenuRowsByIds(frontier);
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
