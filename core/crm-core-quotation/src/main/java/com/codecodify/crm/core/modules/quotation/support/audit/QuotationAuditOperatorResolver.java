package com.codecodify.crm.core.modules.quotation.support.audit;

/**
 * Quotation 模块内部审计操作人 ID 解析接口。
 */
@FunctionalInterface
public interface QuotationAuditOperatorResolver {

    /** 返回当前操作人用户 ID；后台任务或无登录上下文时返回 0。 */
    long resolve();
}
