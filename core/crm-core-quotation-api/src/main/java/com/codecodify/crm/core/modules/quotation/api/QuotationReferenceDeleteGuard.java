package com.codecodify.crm.core.modules.quotation.api;

/**
 * 报价单删除前的跨模块业务引用校验守卫接口：
 * 由持有报价单关联记录的下游模块（如销售订单 {@code order}）实现并注册为 Spring Bean，
 * 在删除报价单事务（已对 {@code crm_quotation} 目标行加 {@code FOR UPDATE} 锁）内逐个调用。
 */
public interface QuotationReferenceDeleteGuard {

    /**
     * 在当前写事务中加锁检查指定报价单是否仍被下游未删除的业务单据引用。
     *
     * @param quotationId 报价单 ID
     * @return 存在关联引用时返回 {@code true}（阻止删除）
     */
    boolean hasActiveReferenceForUpdate(long quotationId);
}
