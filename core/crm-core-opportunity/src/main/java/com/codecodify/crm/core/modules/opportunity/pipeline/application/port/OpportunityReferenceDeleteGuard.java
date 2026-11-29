package com.codecodify.crm.core.modules.opportunity.pipeline.application.port;

/**
 * 删除商机前的下游业务引用检查端口（供报价单、订单等下游实现）。
 */
public interface OpportunityReferenceDeleteGuard {

    /** 在当前写事务中加锁检查指定商机是否存在未删除的下游引用单据。 */
    boolean hasActiveReferenceForUpdate(long opportunityId);
}
