package com.codecodify.crm.core.modules.product.category.domain.repository;

import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;

import java.time.Instant;
import java.util.Optional;

/**
 * 产品分类聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface ProductCategoryRepository {

    /** 按主键加行锁读取未删除的产品分类。 */
    Optional<ProductCategory> lockById(long id);

    /** 插入新建产品分类并返回雪花 ID。 */
    long create(ProductCategory category, long operator, Instant now);

    /** 按变更字段集更新产品分类，无有效行时返回 false。 */
    boolean update(ProductCategory category, long operator, Instant now);

    /** 级联更新子孙分类的 ancestors 前缀。 */
    int replaceDescendantAncestorsPrefix(
            String oldPrefix,
            String newPrefix,
            long operator,
            Instant now);

    /** 逻辑删除产品分类并写入删除审计，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /** 检查同父分类下是否存在同名未删除分类（excludeId 为 null 时不排除）。 */
    boolean existsByParentAndName(long parentId, String name, Long excludeId);

    /** 检查是否存在相同编码的未删除分类（excludeId 为 null 时不排除）。 */
    boolean existsByCode(String code, Long excludeId);

    /** 加锁检查指定分类下是否存在未删除的直接子分类。 */
    boolean existsActiveChildrenForUpdate(long parentId);

    /** 检查指定分类下是否存在启用状态的直接子分类（供停用分类前置校验）。 */
    boolean existsEnabledChildren(long parentId);
}
