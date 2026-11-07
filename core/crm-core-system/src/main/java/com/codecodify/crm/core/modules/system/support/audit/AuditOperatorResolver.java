package com.codecodify.crm.core.modules.system.support.audit;

/**
 * 写操作的审计操作者来源。默认实现适配 CurrentUserAccessor：有真实登录身份取用户 ID，
 * 无登录（种子、系统任务、后台清理）返回 0（系统），不伪造管理员身份。
 */
public interface AuditOperatorResolver {

    long resolve();
}
