package com.codecodify.crm.core.modules.system.role.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.role.application.dto.EffectivePermissions;
import com.codecodify.crm.core.modules.system.role.application.dto.RoleSnapshot;
import com.codecodify.crm.core.modules.system.role.application.port.RoleQueryPort;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.status.EnableStatus;
import com.codecodify.crm.core.modules.system.user.application.dto.UserCredential;
import com.codecodify.crm.core.modules.system.user.application.port.UserQueryPort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 角色管理写操作的公共守卫：先锁 BOSS 行串行化权限变更，再加锁复核操作者
 * 账号状态、BOSS 资格与所需权限。权限不足时返回 403（AccessDeniedException 由安全链转换）。
 */
@Component
public class RoleWriteAuthorizer {

    private final RoleQueryPort queries;
    private final UserQueryPort userQueries;
    private final RolePermissionService rolePermission;
    private final AuditOperatorResolver operatorResolver;

    public RoleWriteAuthorizer(RoleQueryPort queries, UserQueryPort userQueries,
                               RolePermissionService rolePermission, AuditOperatorResolver operatorResolver) {
        this.queries = queries;
        this.userQueries = userQueries;
        this.rolePermission = rolePermission;
        this.operatorResolver = operatorResolver;
    }

    /** 锁定 BOSS 行；BOSS 缺失属严重配置错误。 */
    public RoleSnapshot lockBoss() {
        return queries.lockBossRoleForUpdate()
                .orElseThrow(() -> new BusinessException(SystemErrorCodes.ROLE_NOT_FOUND));
    }

    /** 加锁复核操作者是否持有 BOSS 与所需权限；返回其有效权限集合供授权上限校验。 */
    public EffectivePermissions requireAuthorizedOperator(String requiredPermission) {
        long operatorId = operatorResolver.resolve();
        UserCredential operator = userQueries.lockCredentialById(operatorId)
                .orElseThrow(() -> new AccessDeniedException("操作者不存在或已删除"));
        if (!EnableStatus.isEnabled(operator.status()) || operator.passwordChangeRequired()) {
            throw new AccessDeniedException("操作者状态不允许该操作");
        }
        EffectivePermissions effective = rolePermission.loadEffectiveCurrent(operatorId);
        if (!effective.roleCodes().contains("BOSS")) {
            throw new AccessDeniedException("需要 BOSS 角色");
        }
        if (!effective.permissions().contains(requiredPermission)) {
            throw new AccessDeniedException("缺少权限：" + requiredPermission);
        }
        return effective;
    }
}
