package com.codecodify.crm.core.modules.order.api;

/**
 * 销售订单删除或取消前的跨模块业务引用校验守卫接口：
 * 由持有订单关联记录的下游模块（如回款与回款计划 {@code receipt}）实现并注册为 Spring Bean，
 * 在删除或取消订单事务（已对 {@code crm_order} 目标行加 {@code FOR UPDATE} 锁）内逐个调用。
 */
public interface OrderReferenceDeleteGuard {

    /**
     * 在当前写事务中加锁检查指定销售订单是否仍被下游未删除的业务单据（如回款单、回款计划）引用。
     *
     * @param orderId 销售订单 ID
     * @return 存在关联引用时返回 {@code true}（阻止删除或取消）
     */
    boolean hasActiveReferenceForUpdate(long orderId);
}
