package com.codecodify.crm.core.modules.product.catalog.application.port;

import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageQuery;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 产品档案与价格阶梯只读查询端口。
 */
public interface ProductQueryPort {

    /** 按主键查询未删除的产品档案原始视图。 */
    Optional<ProductView> getProduct(long id);

    /**
     * 在当前事务内对产品行加排他锁并返回未删除产品档案的视图（视图直接取自加锁读到的那一行），
     * 供下游模块写入引用该产品的明细之前调用。必须在写事务内调用。
     */
    Optional<ProductView> lockProduct(long id);

    /** 批量按主键查询未删除的产品档案原始视图。 */
    List<ProductView> getProducts(Collection<Long> ids);

    /** 按规范化 SKU 查询未删除的产品档案原始视图。 */
    Optional<ProductView> getProductBySku(String normalizedSku);

    /** 分页查询产品列表（categoryIds 非空时按分类及子孙分类集合过滤）。 */
    ProductPageView getProductPage(ProductPageQuery query, Set<Long> categoryIds);

    /** 查询指定产品名下的全部未删除数量价格阶梯（按 minQuantity 升序）。 */
    List<ProductPriceTierView> listPriceTiersByProductId(long productId);

    /** 批量查询多个产品的数量价格阶梯映射（key = productId）。 */
    Map<Long, List<ProductPriceTierView>> findPriceTiersByProductIds(Collection<Long> productIds);
}
