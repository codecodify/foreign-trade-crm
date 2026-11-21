package com.codecodify.crm.core.modules.customer.profile.application.port;

/**
 * 客户删除关联单据守卫端口。
 * 供后续商机、报价单、订单等下游模块或内部关联校验实现，阻止删除仍有关联业务单据的客户。
 */
public interface CustomerReferenceDeleteGuard {

    /**
     * 判断指定客户是否存在未清理的关联业务单据（调用时外层事务已持有该客户行锁）。
     *
     * @param customerId 客户 ID
     * @return true 表示存在关联单据、禁止删除；false 表示无关联
     */
    boolean hasActiveReferenceForUpdate(long customerId);
}
