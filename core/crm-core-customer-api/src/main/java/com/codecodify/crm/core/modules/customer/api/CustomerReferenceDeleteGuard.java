package com.codecodify.crm.core.modules.customer.api;

/**
 * 客户删除关联记录检查接口：
 * 由持有客户引用的下游模块（activity、lead、inquiry、opportunity、quotation 等）各自实现并注册为 Spring Bean，
 * 客户模块在删除事务内（已持有客户行锁）逐个调用，任一实现返回 true 即阻止删除。
 * 实现类应只依赖所在模块的查询端口或仓储，不要依赖 {@link CustomerApi} 或客户模块的应用服务，否则会形成构造器循环依赖。
 */
public interface CustomerReferenceDeleteGuard {

    /**
     * 加锁查询指定客户名下是否存在未删除的关联记录（调用时外层事务已持有该客户行锁）。
     * 实现里的查询必须登记数据权限豁免，否则会被按当前操作人的行级范围过滤，漏掉他人名下的关联记录。
     *
     * @param customerId 客户 ID
     * @return true 表示存在关联记录、禁止删除
     */
    boolean hasActiveReferenceForUpdate(long customerId);
}
