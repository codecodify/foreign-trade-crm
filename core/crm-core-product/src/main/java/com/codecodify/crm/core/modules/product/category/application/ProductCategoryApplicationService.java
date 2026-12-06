package com.codecodify.crm.core.modules.product.category.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryCreateCommand;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryTreeNode;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryUpdateCommand;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import com.codecodify.crm.core.modules.product.category.application.port.CategoryProductReferencePort;
import com.codecodify.crm.core.modules.product.category.application.port.ProductCategoryQueryPort;
import com.codecodify.crm.core.modules.product.category.domain.model.CategoryStatus;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import com.codecodify.crm.core.modules.product.support.audit.ProductAuditOperatorResolver;
import com.codecodify.crm.core.modules.product.support.transaction.ProductWriteTransactions;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 产品分类应用服务：
 * 负责多级产品分类增删改查、分类树构建、父子环路与启停保护、产品线默认负责人解析及删除引用保护。
 */
@Service
@RequiredArgsConstructor
public class ProductCategoryApplicationService {

    private final ProductCategoryRepository categoryRepository;
    private final ProductCategoryQueryPort categoryQueries;
    private final Optional<CategoryProductReferencePort> productReferencePort;
    private final CategoryTreeBuilder treeBuilder;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final ProductAuditOperatorResolver operatorResolver;
    private final ProductWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建产品分类。 */
    public long createCategory(ProductCategoryCreateCommand command) {
        Objects.requireNonNull(command, "ProductCategoryCreateCommand 不能为空");
        validateOwnerUserIfPresent(command.ownerUserId());
        CategoryStatus status = CategoryStatus.fromCodeOrDefault(command.status());
        String normalizedCode = ProductCategory.normalizeAndValidateCode(command.code());

        return writeTransactions.required(() -> {
            String parentAncestors = resolveAndLockActiveParentAncestors(command.parentId());
            assertUniqueNameAndCode(command.parentId(), command.name().trim(), normalizedCode, null);

            ProductCategory category = ProductCategory.create(
                    command.parentId(),
                    parentAncestors,
                    command.name(),
                    normalizedCode,
                    command.ownerUserId(),
                    command.sort(),
                    status);
            try {
                return categoryRepository.create(category, operatorResolver.resolve(), clock.instant());
            } catch (DuplicateKeyException _) {
                assertUniqueNameAndCode(command.parentId(), category.name(), category.code(), null);
                throw new BusinessException(ProductErrorCodes.CATEGORY_CODE_DUPLICATE);
            }
        });
    }

    /** 局部更新产品分类（支持移动父分类并级联刷新子孙分类 ancestors）。 */
    public boolean updateCategory(ProductCategoryUpdateCommand command) {
        Objects.requireNonNull(command, "ProductCategoryUpdateCommand 不能为空");
        if (command.ownerUserId().supplied() && command.ownerUserId().orElseNull() != null) {
            validateOwnerUserIfPresent(command.ownerUserId().orElseNull());
        }

        return writeTransactions.required(() -> {
            ProductCategory category = categoryRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND));
            String oldChildPrefix = category.childAncestors();

            if (command.parentId().supplied()) {
                long newParentId = command.parentId().orElseNull();
                String newParentAncestors = resolveAndLockActiveParentAncestors(newParentId);
                category.moveToParent(newParentId, newParentAncestors);
            }
            category.update(
                    command.name(),
                    command.code(),
                    command.ownerUserId(),
                    command.sort(),
                    command.status());

            if (category.changes().contains(ProductCategory.Change.STATUS)
                    && !category.status().isEnabled()
                    && categoryRepository.existsEnabledChildren(category.persistedId())) {
                throw new BusinessException(ProductErrorCodes.CATEGORY_HAS_CHILDREN);
            }

            if (category.changes().contains(ProductCategory.Change.PARENT)
                    || category.changes().contains(ProductCategory.Change.NAME)
                    || category.changes().contains(ProductCategory.Change.CODE)) {
                assertUniqueNameAndCode(
                        category.parentId(),
                        category.name(),
                        category.code(),
                        category.persistedId());
            }

            if (!category.changes().isEmpty()) {
                Instant now = clock.instant();
                long operator = operatorResolver.resolve();
                try {
                    if (!categoryRepository.update(category, operator, now)) {
                        throw new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND);
                    }
                } catch (DuplicateKeyException _) {
                    assertUniqueNameAndCode(
                            category.parentId(),
                            category.name(),
                            category.code(),
                            category.persistedId());
                    throw new BusinessException(ProductErrorCodes.CATEGORY_CODE_DUPLICATE);
                }
                if (category.changes().contains(ProductCategory.Change.PARENT)) {
                    String newChildPrefix = category.childAncestors();
                    categoryRepository.replaceDescendantAncestorsPrefix(
                            oldChildPrefix, newChildPrefix, operator, now);
                }
            }
            return true;
        });
    }

    /** 逻辑删除产品分类（加锁校验无子分类且无关联产品）。 */
    public void deleteCategory(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            categoryRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND));
            if (categoryRepository.existsActiveChildrenForUpdate(id)) {
                throw new BusinessException(ProductErrorCodes.CATEGORY_HAS_CHILDREN);
            }
            if (productReferencePort.map(port -> port.existsActiveProductByCategoryForUpdate(id)).orElse(false)) {
                throw new BusinessException(ProductErrorCodes.CATEGORY_HAS_PRODUCTS);
            }
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!categoryRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND);
            }
        });
    }

    /** 查询单个产品分类详情。 */
    @Transactional(readOnly = true)
    public ProductCategoryView getCategory(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ProductCategoryView view = categoryQueries.getCategory(id)
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND));
        return enrichOwnerNames(List.of(view)).getFirst();
    }

    /** 供跨模块 ProductApi 查询分类原始视图（不存在时返回空）。 */
    @Transactional(readOnly = true)
    public Optional<ProductCategoryView> getCategoryRaw(long id) {
        if (id <= 0L) {
            return Optional.empty();
        }
        return categoryQueries.getCategory(id);
    }

    /** 查询产品分类树（可选按 status 过滤）。 */
    @Transactional(readOnly = true)
    public List<ProductCategoryTreeNode> getCategoryTree(Integer status) {
        if (status != null) {
            CategoryStatus.fromCode(status);
        }
        List<ProductCategoryView> list = enrichOwnerNames(categoryQueries.listCategories(status));
        return treeBuilder.buildTree(list);
    }

    /**
     * 解析指定产品分类（或沿其父分类链向上回溯）的产品线默认负责人用户 ID（要求该员工当前启用）。
     */
    @Transactional(readOnly = true)
    public Optional<Long> resolveCategoryOwnerUserId(long categoryId) {
        if (categoryId <= 0L) {
            return Optional.empty();
        }
        Optional<ProductCategoryView> currentOpt = categoryQueries.getCategory(categoryId);
        if (currentOpt.isEmpty()) {
            return Optional.empty();
        }
        ProductCategoryView current = currentOpt.get();
        if (isActiveOwner(current.ownerUserId())) {
            return Optional.of(current.ownerUserId());
        }
        String ancestors = current.ancestors();
        if (ancestors == null || ancestors.isBlank()) {
            return Optional.empty();
        }
        String[] parts = ancestors.split(",");
        List<Long> ancestorIds = new ArrayList<>();
        for (int i = parts.length - 1; i >= 0; i--) {
            long aid = Long.parseLong(parts[i].trim());
            if (aid > 0L) {
                ancestorIds.add(aid);
            }
        }
        if (ancestorIds.isEmpty()) {
            return Optional.empty();
        }
        Map<Long, ProductCategoryView> ancestorsById = categoryQueries.getCategories(ancestorIds).stream()
                .collect(Collectors.toMap(ProductCategoryView::id, c -> c));
        for (Long ancestorId : ancestorIds) {
            ProductCategoryView parent = ancestorsById.get(ancestorId);
            if (parent != null && isActiveOwner(parent.ownerUserId())) {
                return Optional.of(parent.ownerUserId());
            }
        }
        return Optional.empty();
    }

    private String resolveAndLockActiveParentAncestors(long parentId) {
        if (parentId == ProductCategory.ROOT_PARENT_ID) {
            return ProductCategory.ROOT_ANCESTORS;
        }
        ProductCategory parent = categoryRepository.lockById(parentId)
                .filter(p -> p.status().isEnabled())
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_PARENT_INVALID));
        return parent.ancestors();
    }

    private void assertUniqueNameAndCode(long parentId, String name, String code, Long excludeId) {
        if (categoryRepository.existsByParentAndName(parentId, name, excludeId)) {
            throw new BusinessException(ProductErrorCodes.CATEGORY_NAME_DUPLICATE);
        }
        if (categoryRepository.existsByCode(code, excludeId)) {
            throw new BusinessException(ProductErrorCodes.CATEGORY_CODE_DUPLICATE);
        }
    }

    private void validateOwnerUserIfPresent(Long ownerUserId) {
        if (ownerUserId == null) {
            return;
        }
        UserDto user = userApi.getUser(ownerUserId)
                .filter(u -> u.status() == 0)
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_OWNER_INVALID));
        if (user.deptId() != null) {
            deptApi.getDept(user.deptId())
                    .filter(d -> d.status() == 0)
                    .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_OWNER_INVALID));
        }
    }

    private boolean isActiveOwner(Long ownerUserId) {
        if (ownerUserId == null || ownerUserId <= 0L) {
            return false;
        }
        return userApi.getUser(ownerUserId).filter(u -> u.status() == 0).isPresent();
    }

    private List<ProductCategoryView> enrichOwnerNames(List<ProductCategoryView> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        for (ProductCategoryView item : list) {
            if (item.ownerUserId() != null && item.ownerUserId() > 0L) {
                userIds.add(item.ownerUserId());
            }
        }
        Map<Long, String> userNames = userIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        u -> u.nickname() != null && !u.nickname().isBlank() ? u.nickname() : u.username()));
        return list.stream()
                .map(c -> c.withOwnerUserName(
                        c.ownerUserId() == null ? null : userNames.get(c.ownerUserId())))
                .toList();
    }
}
