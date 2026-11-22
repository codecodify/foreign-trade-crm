package com.codecodify.crm.core.modules.product.category.application.port;

import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 产品分类只读查询端口。
 */
public interface ProductCategoryQueryPort {

    /** 按主键查询未删除的产品分类。 */
    Optional<ProductCategoryView> getCategory(long id);

    /** 批量按主键查询未删除的产品分类。 */
    List<ProductCategoryView> getCategories(Collection<Long> ids);

    /** 查询全部未删除的产品分类列表（可选按 status 过滤）。 */
    List<ProductCategoryView> listCategories(Integer status);

    /** 查询指定分类及其全部未删除子孙分类的 ID 集合（供按分类树筛选产品使用）。 */
    Set<Long> findSelfAndDescendantIds(long categoryId);
}
