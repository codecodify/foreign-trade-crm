package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignMenuCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.CreateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuRow;
import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleDetail;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageQuery;
import com.codecodify.crm.core.modules.system.role.application.dto.RolePageView;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleView;
import com.codecodify.crm.core.modules.system.role.application.dto.UpdateRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 角色管理应用服务：角色分页、详情、新建、编辑、启停、删除及角色菜单分配。
 * 写操作先由方法级安全注解校验 BOSS 与权限，进入写事务后按“BOSS 行 → 用户行 → 角色行 → 关联关系”顺序加锁，
 * 实时复核操作者账号状态、BOSS 资格与权限，再校验授权目标、比对旧集合并按差异更新关联。
 * 授权上限：可授予的菜单权限必须是操作者自身有效权限的子集；非 BOSS 角色不得获得本阶段管理写权限；
 * BOSS 必须保留最低管理权限。预置角色不可删除或修改编码，BOSS 不可禁用。
 */
@Service
public class RoleManagementService {

    /** 本阶段仅 BOSS 可持有的管理写权限串。 */
    static final Set<String> MANAGEMENT_WRITE_PERMS = Set.of(
            "system:role:create", "system:role:update", "system:role:delete",
            "system:role:assign-menu", "system:permission:assign-user-role");
    /** BOSS 必须保留的最低管理权限集。 */
    static final Set<String> BOSS_MIN_PERMS = Set.of(
            "system:role:query", "system:role:create", "system:role:update", "system:role:delete",
            "system:role:assign-menu", "system:menu:query", "system:permission:assign-user-role",
            "system:user:query");
    /** 自定义角色的数据范围固定为 5（仅本人）。 */
    private static final int CUSTOM_DATA_SCOPE = 5;

    private final RoleQueryPort queries;
    private final RoleAssignmentPort assignment;
    private final RolePermissionService rolePermission;
    private final RoleWriteAuthorizer authorizer;
    private final AuditOperatorResolver operatorResolver;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;

    public RoleManagementService(RoleQueryPort queries, RoleAssignmentPort assignment,
                                 RolePermissionService rolePermission, RoleWriteAuthorizer authorizer,
                                 AuditOperatorResolver operatorResolver, Clock clock,
                                 SystemWriteTransactions writeTransactions) {
        this.queries = queries;
        this.assignment = assignment;
        this.rolePermission = rolePermission;
        this.authorizer = authorizer;
        this.operatorResolver = operatorResolver;
        this.clock = clock;
        this.writeTransactions = writeTransactions;
    }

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
        return new RoleDetail(role.id(), role.code(), role.name(), role.dataScope(), role.sort(),
                role.status(), role.remark(), queries.findGrantedMenuIds(id));
    }

    @Transactional(readOnly = true)
    public List<MenuView> listMenus() {
        return List.copyOf(queries.findAllMenus());
    }

    /** 新建自定义角色：默认启用，dataScope=5；编码唯一由唯一索引兜底。 */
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
            } catch (DuplicateKeyException exception) {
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
            return null;
        });
    }

    /** 删除角色：预置角色不可删；仍有用户绑定不可删；同事务逻辑删除角色及其菜单关系。 */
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
            assignment.logicalDeleteRole(id, operator, now);
            return null;
        });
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
                return null;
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
            return null;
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

    private static Set<Long> difference(Set<Long> left, Set<Long> right) {
        Set<Long> result = new LinkedHashSet<>(left);
        result.removeAll(right);
        return result;
    }
}
