package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignDataScopeCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleDetail;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.port.UserDeptPort;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 角色管理应用服务：角色分页、详情、新建、编辑、启停、删除、菜单维护、角色菜单分配及数据范围设置。
 * 写操作先由方法级安全注解校验 BOSS 与权限，进入写事务后按“BOSS 行 → 角色行 → 关联关系”顺序加锁，
 * 涉及部门引用时先按部门 ID 升序加行锁再修改 sys_role_dept，保持与删除部门一致的加锁顺序。
 */
@Service
@RequiredArgsConstructor
public class RoleManagementService {

    /** 仅 BOSS 可持有的管理写权限串。 */
    static final Set<String> MANAGEMENT_WRITE_PERMS = Set.of(
            "system:role:create", "system:role:update", "system:role:delete",
            "system:role:assign-menu", "system:permission:assign-user-role",
            "system:menu:create", "system:menu:update", "system:menu:delete");
    /** BOSS 必须保留的最低管理权限集。 */
    static final Set<String> BOSS_MIN_PERMS = Set.of(
            "system:role:query", "system:role:create", "system:role:update", "system:role:delete",
            "system:role:assign-menu", "system:menu:query", "system:permission:assign-user-role",
            "system:user:query");
    /** 自定义角色默认的数据范围：5（仅本人）。 */
    private static final int CUSTOM_DATA_SCOPE = 5;

    private final RoleQueryPort queries;
    private final RoleAssignmentPort assignment;
    private final RolePermissionService rolePermission;
    private final RoleWriteAuthorizer authorizer;
    private final AuditOperatorResolver operatorResolver;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;
    private final UserDeptPort userDeptPort;

    @Transactional(readOnly = true)
    public RolePageView getRolePage(RolePageQuery query) {
        if (query.status() != null && !EnableStatus.isValid(query.status())) {
            throw new InvalidParameterException("status 只接受 0（启用）或 1（禁用）");
        }
        return queries.findRolePage(query);
    }

    @Transactional(readOnly = true)
    public RoleDetail getRole(long id) {
        RoleView role = queries.findRoleView(id)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
        Set<Long> deptIds = role.dataScope() == 2 ? queries.findRoleDeptIds(id) : Set.of();
        return new RoleDetail(role.id(), role.code(), role.name(), role.dataScope(), role.sort(),
                role.status(), role.remark(), queries.findGrantedMenuIds(id), deptIds);
    }

    @Transactional(readOnly = true)
    public List<MenuView> listMenus() {
        return List.copyOf(queries.findAllMenus());
    }

    /** 新建自定义角色：默认启用，dataScope=5；编码唯一性由数据库唯一索引保证。 */
    public long createRole(CreateRoleCommand command) {
        return writeTransactions.required(() -> {
            authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:role:create");
            if (queries.existsActiveCode(command.code())) {
                throw new BusinessException(SystemErrorCodes.ROLE_CODE_EXISTS);
            }
            try {
                return assignment.createRole(command.code(), command.name(), CUSTOM_DATA_SCOPE,
                        command.sort(), EnableStatus.ENABLED, command.remark(),
                        operatorResolver.resolve(), clock.instant());
            } catch (DuplicateKeyException _) {
                throw new BusinessException(SystemErrorCodes.ROLE_CODE_EXISTS);
            }
        });
    }

    /** 编辑角色：编码与 dataScope 不变；BOSS 不允许禁用。 */
    public void updateRole(UpdateRoleCommand command) {
        writeTransactions.required(() -> {
            authorizer.lockBoss();
            Set<String> operatorPerms = authorizer.requireAuthorizedOperator("system:role:update").permissions();
            RoleSnapshot role = queries.lockRoleForUpdate(command.id())
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
            if (role.boss() && !EnableStatus.isEnabled(command.status())) {
                throw new BusinessException(SystemErrorCodes.ROLE_PRESET_PROTECTED);
            }
            if (!EnableStatus.isEnabled(role.status()) && EnableStatus.isEnabled(command.status())
                    && !operatorPerms.containsAll(rolePermission.effectivePermissionsOfRole(role.id()))) {
                throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
            }
            assignment.updateRole(command.id(), command.name(), command.sort(), command.status(),
                    command.remark(), operatorResolver.resolve(), clock.instant());
        });
    }

    /** 删除角色：预置角色不可删；仍有用户绑定不可删；同事务逻辑删除角色及其菜单与部门关联。 */
    public void deleteRole(long id) {
        writeTransactions.required(() -> {
            authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:role:delete");
            RoleSnapshot role = queries.lockRoleForUpdate(id)
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
            if (role.preset()) {
                throw new BusinessException(SystemErrorCodes.ROLE_PRESET_PROTECTED);
            }
            if (queries.hasActiveUserReferenceForUpdate(id)) {
                throw new BusinessException(SystemErrorCodes.ROLE_REFERENCED_BY_USER);
            }
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            assignment.logicalDeleteRoleMenus(id, operator, now);
            assignment.logicalDeleteRoleDepts(id, operator, now);
            assignment.logicalDeleteRole(id, operator, now);
        });
    }

    /**
     * 角色数据范围分配：BOSS 固定为 1（全部）不可修改；
     * dataScope=2 时先按部门 ID 升序加行锁确认部门存在，再差异更新 sys_role_dept；其他范围清理已有关联。
     */
    public void assignDataScope(AssignDataScopeCommand command) {
        writeTransactions.required(() -> {
            if (command.dataScope() == 2) {
                command.deptIds().stream().sorted().forEach(deptId -> userDeptPort.lockDeptForUpdate(deptId)
                        .orElseThrow(() -> new BusinessException(SystemErrorCodes.DEPT_NOT_FOUND)));
            }
            authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:role:update");
            RoleSnapshot role = queries.lockRoleForUpdate(command.roleId())
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
            if (role.boss()) {
                throw new BusinessException(SystemErrorCodes.ROLE_PRESET_PROTECTED);
            }
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            if (command.dataScope() == 2) {
                Set<Long> current = queries.lockActiveDeptIds(command.roleId());
                Set<Long> target = command.deptIds();
                assignment.setRoleDepts(command.roleId(), difference(current, target),
                        difference(target, current), operator, now);
                assignment.updateRoleDataScope(command.roleId(), 2, operator, now);
            } else {
                assignment.logicalDeleteRoleDepts(command.roleId(), operator, now);
                assignment.updateRoleDataScope(command.roleId(), command.dataScope(), operator, now);
            }
        });
    }

    /** 新建菜单：若 parentId > 0 校验父菜单存在且不能为按钮类型。 */
    public long createMenu(CreateMenuCommand command) {
        return writeTransactions.required(() -> {
            authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:menu:create");
            if (command.parentId() > 0) {
                MenuRow parent = queries.lockMenuForUpdate(command.parentId())
                        .orElseThrow(() -> new BusinessException(SystemErrorCodes.MENU_PARENT_NOT_FOUND));
                if (parent.type() == CreateMenuCommand.TYPE_BUTTON) {
                    throw new InvalidParameterException("按钮不能作为父级菜单");
                }
            }
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            return assignment.createMenu(command.parentId(), command.name(), command.type(),
                    command.perms(), command.path(), command.icon(), command.sort(), command.status(),
                    operator, now);
        });
    }

    /** 编辑菜单：校验子菜单互斥、父子成环与父级非按钮，更新后复核 BOSS 最低管理权限不丢失。 */
    public void updateMenu(UpdateMenuCommand command) {
        writeTransactions.required(() -> {
            RoleSnapshot boss = authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:menu:update");
            queries.lockMenuForUpdate(command.id())
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.MENU_NOT_FOUND));
            if (command.type() == CreateMenuCommand.TYPE_BUTTON && queries.hasActiveChildMenuForUpdate(command.id())) {
                throw new BusinessException(SystemErrorCodes.MENU_HAS_CHILDREN);
            }
            checkNoMenuCycle(command.id(), command.parentId());
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            assignment.updateMenu(command.id(), command.parentId(), command.name(), command.type(),
                    command.perms(), command.path(), command.icon(), command.sort(), command.status(),
                    operator, now);
            if (!rolePermission.effectivePermissionsOfRole(boss.id()).containsAll(BOSS_MIN_PERMS)) {
                throw new BusinessException(SystemErrorCodes.BOSS_MIN_PERMISSION_REQUIRED);
            }
        });
    }

    /** 删除菜单：预置菜单（ID <= 23）受保护禁止删除；有未删除子菜单禁止删除；级联逻辑删除角色菜单关联及菜单自身。 */
    public void deleteMenu(long id) {
        writeTransactions.required(() -> {
            authorizer.lockBoss();
            authorizer.requireAuthorizedOperator("system:menu:delete");
            queries.lockMenuForUpdate(id)
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.MENU_NOT_FOUND));
            if (id <= 23L) {
                throw new BusinessException(SystemErrorCodes.MENU_PRESET_PROTECTED);
            }
            if (queries.hasActiveChildMenuForUpdate(id)) {
                throw new BusinessException(SystemErrorCodes.MENU_HAS_CHILDREN);
            }
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            assignment.logicalDeleteRoleMenusByMenu(id, operator, now);
            assignment.logicalDeleteMenu(id, operator, now);
        });
    }

    private void checkNoMenuCycle(long targetId, long newParentId) {
        if (newParentId == 0) {
            return;
        }
        if (newParentId == targetId) {
            throw new BusinessException(SystemErrorCodes.MENU_PARENT_CYCLIC);
        }
        MenuRow lockedParent = queries.lockMenuForUpdate(newParentId)
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.MENU_PARENT_NOT_FOUND));
        if (lockedParent.type() == CreateMenuCommand.TYPE_BUTTON) {
            throw new InvalidParameterException("按钮不能作为父级菜单");
        }
        List<MenuRow> allMenus = queries.findAllMenuRows();
        Map<Long, MenuRow> menuMap = allMenus.stream()
                .collect(Collectors.toMap(MenuRow::id, r -> r, (a, _) -> a));

        Set<Long> visited = new HashSet<>();
        long current = newParentId;
        while (current != 0) {
            if (current == targetId || !visited.add(current)) {
                throw new BusinessException(SystemErrorCodes.MENU_PARENT_CYCLIC);
            }
            MenuRow node = menuMap.get(current);
            if (node == null) {
                break;
            }
            current = node.parentId();
        }
    }

    /** 角色菜单分配：以 menuIds 为完整目标集合，expectedMenuIds 为旧集合；比较后只写差异。 */
    public void assignMenu(AssignMenuCommand command) {
        writeTransactions.required(() -> {
            authorizer.lockBoss();
            Set<String> operatorPerms = authorizer.requireAuthorizedOperator("system:role:assign-menu").permissions();
            RoleSnapshot role = queries.lockRoleForUpdate(command.roleId())
                    .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
            Set<Long> current = Set.copyOf(queries.lockActiveMenuIds(command.roleId()));
            Set<Long> target = command.menuIds();
            if (current.equals(target)) {
                return;
            }
            if (!current.equals(command.expectedMenuIds())) {
                throw new BusinessException(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
            }
            Set<Long> added = difference(target, current);
            if (!added.isEmpty()) {
                applyCeiling(rolePermission.validateAssignableMenus(added), operatorPerms, role.boss());
            }
            if (role.boss() && !rolePermission.effectivePermissionsOfMenus(target).containsAll(BOSS_MIN_PERMS)) {
                throw new BusinessException(SystemErrorCodes.BOSS_MIN_PERMISSION_REQUIRED);
            }
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            assignment.setRoleMenus(command.roleId(), difference(current, target), added, operator, now);
        });
    }

    /** 授权上限：新增带权限串的菜单，其权限必须是操作者有效权限的子集；非 BOSS 角色不得获得管理写权限。 */
    private static void applyCeiling(List<MenuRow> targets, Set<String> operatorPerms, boolean targetIsBoss) {
        for (MenuRow menu : targets) {
            if (!menu.hasPerm()) {
                continue;
            }
            if (!operatorPerms.contains(menu.perms())) {
                throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
            }
            if (!targetIsBoss && MANAGEMENT_WRITE_PERMS.contains(menu.perms())) {
                throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
            }
        }
    }

    static Set<Long> difference(Set<Long> left, Set<Long> right) {
        Set<Long> result = new LinkedHashSet<>(left);
        result.removeAll(right);
        return result;
    }
}
