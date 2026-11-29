package com.codecodify.crm.core.modules.lead.api;

/**
 * 线索删除前的跨模块业务引用校验守卫接口：
 * 由持有线索关联记录的下游模块（如询盘 {@code inquiry}）实现并注册为 Spring Bean，
 * 在删除线索事务（已对 {@code crm_lead} 目标行加 {@code FOR UPDATE} 锁）内逐个调用。
 */
public interface LeadReferenceDeleteGuard {

    /**
     * 在当前写事务中加锁检查指定线索是否仍被下游未删除的业务单据引用。
     *
     * @param leadId 线索 ID
     * @return 存在关联引用时返回 {@code true}（阻止删除）
     */
    boolean hasActiveReferenceForUpdate(long leadId);
}
