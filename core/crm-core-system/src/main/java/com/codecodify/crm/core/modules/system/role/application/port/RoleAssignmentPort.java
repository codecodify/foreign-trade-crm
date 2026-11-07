package com.codecodify.crm.core.modules.system.role.application.port;

import java.time.Instant;

/**
 * 用户角色授权的写入契约；由持久化适配器实现。用于种子/内部绑定（如管理员绑定 BOSS），
 * 非本阶段 HTTP 授权管理端点。写入带审计，遵循逻辑删除与唯一索引约定。
 */
public interface RoleAssignmentPort {

    /** 幂等绑定：已存在未删除授权则不变，否则写入并带审计；在同一事务内执行。 */
    void assignUserRoleIfAbsent(long userId, long roleId, long operator, Instant now);
}
