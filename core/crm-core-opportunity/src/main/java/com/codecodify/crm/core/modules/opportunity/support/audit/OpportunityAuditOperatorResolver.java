package com.codecodify.crm.core.modules.opportunity.support.audit;

/**
 * Opportunity 模块内部审计操作人 ID 解析接口。
 */
@FunctionalInterface
public interface OpportunityAuditOperatorResolver {

    /** 返回当前操作人用户 ID；后台任务或无登录上下文时返回 0。 */
    long resolve();
}
