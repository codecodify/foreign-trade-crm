package com.codecodify.crm.core.modules.product.category.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.category.domain.model.CategoryStatus;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * 产品分类仓储与查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class ProductCategoryPersistenceAdapter
        implements ProductCategoryRepository, ProductCategoryQueryPort {

    private final ProductCategoryMapper mapper;

    @Override
    public Optional<ProductCategory> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(ProductCategoryPO::toDomain);
    }

    @Override
    public long create(ProductCategory category, long operator, Instant now) {
        if (category.id() != null) {
            throw new IllegalArgumentException("新建分类不能已有 ID");
        }
        ProductCategoryPO row = ProductCategoryPO.fromNew(category, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("产品分类插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(ProductCategory category, long operator, Instant now) {
        var update = Wrappers.<ProductCategoryPO>lambdaUpdate().eq(ProductCategoryPO::getId, category.persistedId());
        for (var change : category.changes()) {
            switch (change) {
                case PARENT -> {
                    update.set(ProductCategoryPO::getParentId, category.parentId());
                    update.set(ProductCategoryPO::getAncestors, category.ancestors());
                }
                case NAME -> update.set(ProductCategoryPO::getName, category.name());
                case CODE -> update.set(ProductCategoryPO::getCode, category.code());
                case OWNER_USER_ID -> update.set(ProductCategoryPO::getOwnerUserId, category.ownerUserId());
                case SORT -> update.set(ProductCategoryPO::getSort, category.sort());
                case STATUS -> update.set(ProductCategoryPO::getStatus, category.status().code());
            }
        }
        update.set(ProductCategoryPO::getUpdater, operator).set(ProductCategoryPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public int replaceDescendantAncestorsPrefix(
            String oldPrefix,
            String newPrefix,
            long operator,
            Instant now) {
        return mapper.replaceDescendantAncestorsPrefix(oldPrefix, newPrefix, operator, now);
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public boolean existsByParentAndName(long parentId, String name, Long excludeId) {
        var query = Wrappers.<ProductCategoryPO>lambdaQuery()
                .eq(ProductCategoryPO::getParentId, parentId)
                .eq(ProductCategoryPO::getName, name);
        if (excludeId != null) {
            query.ne(ProductCategoryPO::getId, excludeId);
        }
        return mapper.selectCount(query) > 0;
    }

    @Override
    public boolean existsByCode(String code, Long excludeId) {
        var query = Wrappers.<ProductCategoryPO>lambdaQuery()
                .eq(ProductCategoryPO::getCode, code);
        if (excludeId != null) {
            query.ne(ProductCategoryPO::getId, excludeId);
        }
        return mapper.selectCount(query) > 0;
    }

    @Override
    public boolean existsActiveChildrenForUpdate(long parentId) {
        return mapper.selectActiveChildIdForUpdate(parentId) != null;
    }

    @Override
    public boolean existsEnabledChildren(long parentId) {
        var query = Wrappers.<ProductCategoryPO>lambdaQuery()
                .eq(ProductCategoryPO::getParentId, parentId)
                .eq(ProductCategoryPO::getStatus, CategoryStatus.ENABLED.code());
        return mapper.selectCount(query) > 0;
    }

    @Override
    public Optional<ProductCategoryView> getCategory(long id) {
        return Optional.ofNullable(mapper.selectById(id)).map(ProductCategoryPO::toView);
    }

    @Override
    public List<ProductCategoryView> getCategories(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return mapper.selectByIds(Set.copyOf(ids)).stream()
                .map(ProductCategoryPO::toView)
                .toList();
    }

    @Override
    public List<ProductCategoryView> listCategories(Integer status) {
        var query = Wrappers.<ProductCategoryPO>lambdaQuery();
        if (status != null) {
            query.eq(ProductCategoryPO::getStatus, status);
        }
        query.orderByAsc(ProductCategoryPO::getSort)
                .orderByAsc(ProductCategoryPO::getId);
        return mapper.selectList(query).stream()
                .map(ProductCategoryPO::toView)
                .toList();
    }

    @Override
    public Set<Long> findSelfAndDescendantIds(long categoryId) {
        List<Long> ids = mapper.selectSelfAndDescendantIds(categoryId);
        return ids == null || ids.isEmpty() ? Set.of(categoryId) : Set.copyOf(ids);
    }
}
