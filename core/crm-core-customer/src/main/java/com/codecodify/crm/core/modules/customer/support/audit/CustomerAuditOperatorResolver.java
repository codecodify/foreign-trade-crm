package com.codecodify.crm.core.modules.customer.support.audit;

/**
 * Customer 模块写操作的审计操作人读取接口。
 * 已登录时返回当前用户 ID，无登录上下文（后台任务等）时返回 0。
 */
public interface CustomerAuditOperatorResolver {

    long resolve();
}
