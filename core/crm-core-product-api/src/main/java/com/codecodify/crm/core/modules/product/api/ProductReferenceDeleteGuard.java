package com.codecodify.crm.core.modules.product.api;

/**
 * 产品删除关联记录检查接口：
 * 由在明细中引用产品的下游模块（opportunity、quotation 等）各自实现并注册为 Spring Bean，
 * 产品模块在删除事务内（已持有产品行锁）逐个调用，任一实现返回 true 即阻止删除。
 * 实现类应只依赖所在模块的查询端口或仓储，不要依赖 {@link ProductApi} 或产品模块的应用服务，否则会形成构造器循环依赖。
 */
public interface ProductReferenceDeleteGuard {

    /**
     * 加锁查询指定产品是否仍被未删除的下游明细引用（调用时外层事务已持有产品行锁）。
     * 实现里的查询必须登记数据权限豁免，否则会被按当前操作人的行级范围过滤，漏掉他人名下的引用。
     *
     * @param productId 产品 ID
     * @return true 表示仍被引用、禁止删除
     */
    boolean hasActiveReferenceForUpdate(long productId);
}
