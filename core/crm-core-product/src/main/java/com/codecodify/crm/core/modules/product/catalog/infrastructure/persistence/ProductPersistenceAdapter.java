package com.codecodify.crm.core.modules.product.catalog.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageQuery;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPageView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.catalog.application.port.ProductQueryPort;
import com.codecodify.crm.core.modules.product.catalog.domain.model.PriceTier;
import com.codecodify.crm.core.modules.product.catalog.domain.model.Product;
import com.codecodify.crm.core.modules.product.catalog.domain.model.ProductPriceTiers;
import com.codecodify.crm.core.modules.product.catalog.domain.repository.ProductRepository;
import com.codecodify.crm.core.modules.product.category.application.port.CategoryProductReferencePort;
import com.codecodify.crm.core.modules.product.support.persistence.ProductSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * 产品档案与价格阶梯仓储、查询及分类引用检查端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class ProductPersistenceAdapter
        implements ProductRepository, ProductQueryPort, CategoryProductReferencePort {

    private final ProductMapper productMapper;
    private final ProductPriceTierMapper tierMapper;

    @Override
    public Optional<Product> lockById(long id) {
        return Optional.ofNullable(productMapper.selectByIdForUpdate(id)).map(ProductPO::toDomain);
    }

    @Override
    public long create(Product product, long operator, Instant now) {
        if (product.id() != null) {
            throw new IllegalArgumentException("新建产品不能已有 ID");
        }
        ProductPO row = ProductPO.fromNew(product, operator, now);
        if (productMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("产品插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(Product product, long operator, Instant now) {
        var update = Wrappers.<ProductPO>lambdaUpdate().eq(ProductPO::getId, product.persistedId());
        for (var change : product.changes()) {
            switch (change) {
                case SKU -> update.set(ProductPO::getSku, product.sku());
                case NAME -> update.set(ProductPO::getName, product.name());
                case NAME_EN -> update.set(ProductPO::getNameEn, product.nameEn());
                case CATEGORY -> update.set(ProductPO::getCategoryId, product.categoryId());
                case UNIT -> update.set(ProductPO::getUnit, product.unit());
                case MOQ -> update.set(ProductPO::getMoq, product.moq());
                case SPEC -> update.set(ProductPO::getSpec, product.spec());
                case HS_CODE -> update.set(ProductPO::getHsCode, product.hsCode());
                case PRICING -> {
                    update.set(ProductPO::getCurrency, product.currency());
                    update.set(ProductPO::getBasePrice, product.basePrice());
                    update.set(ProductPO::getFloorPrice, product.floorPrice());
                    update.set(ProductPO::getCostPrice, product.costPrice());
                }
                case STATUS -> update.set(ProductPO::getStatus, product.status().code());
                case REMARK -> update.set(ProductPO::getRemark, product.remark());
            }
        }
        update.set(ProductPO::getUpdater, operator).set(ProductPO::getUpdateTime, now);
        return productMapper.update(null, update) > 0;
    }

    @Override
    public void replacePriceTiers(long productId, ProductPriceTiers priceTiers, long operator, Instant now) {
        tierMapper.logicalDeleteByProductId(productId, operator, now, now.toEpochMilli());
        if (priceTiers == null || priceTiers.isEmpty()) {
            return;
        }
        for (PriceTier tier : priceTiers.asList()) {
            tierMapper.insert(ProductPriceTierPO.fromNew(productId, tier, operator, now));
        }
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        long deletedMillis = now.toEpochMilli();
        tierMapper.logicalDeleteByProductId(id, operator, now, deletedMillis);
        return productMapper.logicalDeleteWithAudit(id, operator, now, deletedMillis) > 0;
    }

    @Override
    public boolean existsBySku(String sku, Long excludeId) {
        var query = Wrappers.<ProductPO>lambdaQuery().eq(ProductPO::getSku, sku);
        if (excludeId != null) {
            query.ne(ProductPO::getId, excludeId);
        }
        return productMapper.selectCount(query) > 0;
    }

    @Override
    public boolean existsActiveProductByCategoryForUpdate(long categoryId) {
        return productMapper.selectActiveIdByCategoryForUpdate(categoryId) != null;
    }

    @Override
    public Optional<ProductView> getProduct(long id) {
        return Optional.ofNullable(productMapper.selectById(id)).map(ProductPO::toView);
    }

    @Override
    public Optional<ProductView> lockProduct(long id) {
        return Optional.ofNullable(productMapper.selectByIdForUpdate(id)).map(ProductPO::toView);
    }

    @Override
    public List<ProductView> getProducts(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return productMapper.selectByIds(Set.copyOf(ids)).stream()
                .map(ProductPO::toView)
                .toList();
    }

    @Override
    public Optional<ProductView> getProductBySku(String normalizedSku) {
        var query = Wrappers.<ProductPO>lambdaQuery().eq(ProductPO::getSku, normalizedSku);
        return Optional.ofNullable(productMapper.selectOne(query)).map(ProductPO::toView);
    }

    @Override
    public ProductPageView getProductPage(ProductPageQuery request, Set<Long> categoryIds) {
        ProductPageQuery query = request == null ? ProductPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<ProductPO> condition = Wrappers.<ProductPO>lambdaQuery();
        if (categoryIds != null && !categoryIds.isEmpty()) {
            condition.in(ProductPO::getCategoryId, categoryIds);
        } else if (query.categoryId() != null) {
            condition.eq(ProductPO::getCategoryId, query.categoryId());
        }
        if (query.status() != null) {
            condition.eq(ProductPO::getStatus, query.status());
        }
        String pattern = ProductSqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(sku LIKE {0} ESCAPE '\\\\' OR name LIKE {0} ESCAPE '\\\\' OR name_en LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern, pattern);
        }
        condition.orderByAsc(ProductPO::getId);

        long total = productMapper.selectCount(condition);
        if (total == 0L) {
            return new ProductPageView(0L, List.of());
        }
        Page<ProductPO> page = productMapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new ProductPageView(
                total,
                page.getRecords().stream().map(ProductPO::toView).toList());
    }

    @Override
    public List<ProductPriceTierView> listPriceTiersByProductId(long productId) {
        return tierMapper.selectByProductId(productId).stream()
                .map(ProductPriceTierPO::toView)
                .toList();
    }

    @Override
    public Map<Long, List<ProductPriceTierView>> findPriceTiersByProductIds(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        List<ProductPriceTierPO> rows = tierMapper.selectByProductIds(Set.copyOf(productIds));
        Map<Long, List<ProductPriceTierView>> grouped = new LinkedHashMap<>();
        for (ProductPriceTierPO row : rows) {
            grouped.computeIfAbsent(row.getProductId(), _ -> new ArrayList<>())
                    .add(row.toView());
        }
        return Map.copyOf(grouped);
    }
}
