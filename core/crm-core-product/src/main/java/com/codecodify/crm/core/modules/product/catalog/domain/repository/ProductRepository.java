package com.codecodify.crm.core.modules.product.catalog.domain.repository;

import com.codecodify.crm.core.modules.product.catalog.domain.model.Product;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPriceTiers;

import java.time.Instant;
import java.util.Optional;

/**
 * 产品档案与数量价格阶梯聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface ProductRepository {

    /** 按主键加行锁读取未删除的产品档案。 */
    Optional<Product> lockById(long id);

    /** 插入新建产品档案并返回雪花 ID。 */
    long create(Product product, long operator, Instant now);

    /** 按变更字段集更新产品档案，无有效行时返回 false。 */
    boolean update(Product product, long operator, Instant now);

    /** 整组替换指定产品的数量价格阶梯（先逻辑删除旧阶梯，再批量插入新阶梯）。 */
    void replacePriceTiers(long productId, ProductPriceTiers priceTiers, long operator, Instant now);

    /** 逻辑删除产品及其名下全部数量价格阶梯，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /** 检查指定 SKU 编码是否已被未删除产品占用（excludeId 为 null 时不排除）。 */
    boolean existsBySku(String sku, Long excludeId);
}
