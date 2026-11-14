package com.codecodify.crm.core.modules.system.support.audit;

/**
 * 写操作的审计操作人读取接口。已登录时返回当前用户 ID，
 * 初始化数据、定时任务等无登录场景返回 0（系统），不伪造管理员身份。
 */
public interface AuditOperatorResolver {

    long resolve();
}
