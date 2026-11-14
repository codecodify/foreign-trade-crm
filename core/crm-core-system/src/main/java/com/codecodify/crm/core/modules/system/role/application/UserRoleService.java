package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.auth.application.port.InitialAdminGuard;
import com.codecodify.crm.core.modules.system.role.application.dto.AssignUserRoleCommand;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.port.RoleAssignmentPort;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户角色分配应用服务：将角色分配给员工或撤权。写操作先由方法级安全注解校验 BOSS 与权限，
 * 写事务内按“BOSS 行 → 用户行 → 角色行 → 关联关系”顺序加锁并实时复核操作者，再校验目标、比对旧集合并按差异写入。
 * 约束：不能为任何用户新增 BOSS 绑定；初始管理员的 BOSS 绑定必须保留；可授予角色的有效权限
 * 必须是操作者有效权限的子集；新增角色必须存在、启用且未删除，已绑定的禁用角色可保留或移除。
 */
@Service
public class UserRoleService {

    private final RoleQueryPort queries;
    private final RoleAssignmentPort assignment;
    private final RolePermissionService rolePermission;
    private final RoleWriteAuthorizer authorizer;
    private final UserQueryPort userQueries;
    private final InitialAdminGuard initialAdminGuard;
    private final AuditOperatorResolver operatorResolver;
    private final Clock clock;
    private final SystemWriteTransactions writeTransactions;

    public UserRoleService(RoleQueryPort queries, RoleAssignmentPort assignment,
                           RolePermissionService rolePermission, RoleWriteAuthorizer authorizer,
                           UserQueryPort userQueries, InitialAdminGuard initialAdminGuard,
                           AuditOperatorResolver operatorResolver, Clock clock,
                           SystemWriteTransactions writeTransactions) {
        this.queries = queries;
        this.assignment = assignment;
        this.rolePermission = rolePermission;
        this.authorizer = authorizer;
        this.userQueries = userQueries;
        this.initialAdminGuard = initialAdminGuard;
        this.operatorResolver = operatorResolver;
        this.clock = clock;
        this.writeTransactions = writeTransactions;
    }

    /** 目标用户当前有效（未逻辑删除）关联的角色 ID 集合，按 ID 升序；含已绑定的禁用角色。 */
    @Transactional(readOnly = true)
    public Set<Long> listUserRoles(long userId) {
        userQueries.getUser(userId).orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
        return queries.findUserRoleIds(userId);
    }

    /** 用户角色分配：以 roleIds 为完整目标集合，expectedRoleIds 为旧集合；比较后只写差异。 */
    public void assignUserRole(AssignUserRoleCommand command) {
        writeTransactions.required(() -> {
            long bossId = authorizer.lockBoss().id();
            long operatorId = operatorResolver.resolve();
            if (operatorId <= 0) {
                throw new AccessDeniedException("无权限访问");
            }
            List<Long> userIds = new ArrayList<>();
            userIds.add(operatorId);
            if (command.userId() != operatorId) {
                userIds.add(command.userId());
            }
            userIds.sort(Long::compareTo);
            UserCredential targetUser = null;
            for (long userId : userIds) {
                var locked = userQueries.lockCredentialById(userId);
                if (userId == command.userId()) {
                    targetUser = locked.orElseThrow(() -> new BusinessException(SystemErrorCodes.USER_NOT_FOUND));
                } else if (locked.isEmpty()) {
                    throw new AccessDeniedException("无权限访问");
                }
            }
            Set<String> operatorPerms =
                    authorizer.requireAuthorizedOperator("system:permission:assign-user-role").permissions();
            Set<Long> target = command.roleIds();
            // 旧集合匹配后才会写入，所有待变更角色都在旧集合和目标集合中。
            Set<Long> affectedRoles = new LinkedHashSet<>(command.expectedRoleIds());
            affectedRoles.addAll(target);
            Set<Long> enabledRoles = queries.lockRolesForUpdate(affectedRoles).stream()
                    .filter(role -> EnableStatus.isEnabled(role.status()))
                    .map(RoleSnapshot::id)
                    .collect(Collectors.toSet());
            Set<Long> current = Set.copyOf(queries.lockActiveUserRoleIds(command.userId()));
            if (current.equals(target)) {
                return null;
            }
            if (!current.equals(command.expectedRoleIds())) {
                throw new BusinessException(SystemErrorCodes.SYSTEM_CONCURRENT_MODIFICATION);
            }
            Set<Long> toAdd = difference(target, current);
            if (!EnableStatus.isEnabled(targetUser.status()) && !toAdd.isEmpty()) {
                throw new BusinessException(SystemErrorCodes.USER_DISABLED);
            }
            if (!enabledRoles.containsAll(toAdd)) {
                throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
            }
            if (toAdd.contains(bossId)) {
                throw new BusinessException(SystemErrorCodes.ROLE_BOSS_ASSIGN_FORBIDDEN);
            }
            if (current.contains(bossId) && !target.contains(bossId)
                    && initialAdminGuard.isInitialAdmin(command.userId())) {
                throw new BusinessException(SystemErrorCodes.INITIAL_ADMIN_PROTECTED);
            }
            for (long roleId : toAdd) {
                if (!operatorPerms.containsAll(rolePermission.effectivePermissionsOfRole(roleId))) {
                    throw new BusinessException(SystemErrorCodes.ROLE_ASSIGN_INVALID);
                }
            }
            assignment.setUserRoles(command.userId(), difference(current, target), toAdd,
                    operatorResolver.resolve(), clock.instant());
            return null;
        });
    }

    private static Set<Long> difference(Set<Long> left, Set<Long> right) {
        Set<Long> result = new LinkedHashSet<>(left);
        result.removeAll(right);
        return result;
    }
}
