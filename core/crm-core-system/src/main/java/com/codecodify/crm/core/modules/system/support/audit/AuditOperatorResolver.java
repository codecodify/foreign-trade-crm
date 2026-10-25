package com.codecodify.crm.core.modules.system.support.audit;

/**
 * 写操作的审计操作者来源。默认实现返回 0（系统，与种子一致）；
 * 01 认证登录落地后替换为适配 CurrentUserAccessor 的实现，不伪造管理员身份。
 */
public interface AuditOperatorResolver {

    long resolve();
}
