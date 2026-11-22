package com.codecodify.crm.core.modules.product.category.application.port;

/**
 * 产品分类与产品档案引用检查协作端口：
 * 由 catalog 子域实现，使删除分类前可在事务内加锁检查该分类下是否仍存在未删除产品。
 */
public interface CategoryProductReferencePort {

    /** 加锁检查指定分类下是否存在未删除的产品记录。 */
    boolean existsActiveProductByCategoryForUpdate(long categoryId);
}
