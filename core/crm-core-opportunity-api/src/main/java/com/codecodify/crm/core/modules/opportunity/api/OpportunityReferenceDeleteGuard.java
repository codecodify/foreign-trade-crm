package com.codecodify.crm.core.modules.opportunity.api;

/**
 * 商机删除关联单据检查接口：
 * 由引用商机的下游模块（quotation、order 等）各自实现并注册为 Spring Bean，
 * 商机模块在删除事务内（已持有商机行锁）逐个调用，任一实现返回 true 即阻止删除。
 * 实现类应只依赖所在模块的查询端口或仓储，不要依赖 {@link OpportunityApi} 或商机模块的应用服务，否则会形成构造器循环依赖。
 */
public interface OpportunityReferenceDeleteGuard {

    /**
     * 加锁查询指定商机是否仍被未删除的下游单据引用（调用时外层事务已持有商机行锁）。
     * 实现里的查询必须登记数据权限豁免，否则会被按当前操作人的行级范围过滤，漏掉他人名下的单据。
     *
     * @param opportunityId 商机 ID
     * @return true 表示仍被引用、禁止删除
     */
    boolean hasActiveReferenceForUpdate(long opportunityId);
}
