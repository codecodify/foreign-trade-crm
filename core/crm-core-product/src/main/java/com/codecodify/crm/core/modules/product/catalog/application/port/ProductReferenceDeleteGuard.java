package com.codecodify.crm.core.modules.product.catalog.application.port;

/**
 * 产品删除关联引用保护端口：
 * 供后续商机（opportunity）、报价单（quotation）、销售订单（order）模块注册实现，
 * 阻止删除已被业务单据引用的产品档案。
 */
public interface ProductReferenceDeleteGuard {

    /** 在删除产品事务内加锁检查指定产品是否仍被有效业务单据引用。 */
    boolean hasActiveReferenceForUpdate(long productId);
}
