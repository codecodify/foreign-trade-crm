package com.codecodify.crm.core.modules.product.catalog.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.product.ProductErrorCodes;
import com.codecodify.crm.core.modules.product.category.domain.model.ProductCategory;
import com.codecodify.crm.core.modules.product.category.domain.repository.ProductCategoryRepository;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 产品底价/成本价权限与所属分类有效性守卫（包内可见）：
 * 统一封装 product:price:view-cost 权限判定与父级分类加锁校验。
 */
@Component
@RequiredArgsConstructor
class ProductPriceAccessGuard {

    static final String PERM_VIEW_COST_PRICE = "product:price:view-cost";

    private final ProductCategoryRepository categoryRepository;
    private final PermissionChecker permissionChecker;

    /** 判断当前登录用户是否拥有查看与维护底价/成本价（product:price:view-cost）的权限。 */
    boolean canViewOrEditCostPrice() {
        return permissionChecker.hasPermission(PERM_VIEW_COST_PRICE);
    }

    /**
     * 当请求尝试设置或修改底价（floorPrice）或成本价（costPrice）时，
     * 校验当前登录用户必须拥有 product:price:view-cost 权限。
     */
    void assertCanEditCostOrFloorPriceIfSupplied(boolean floorOrCostSupplied) {
        if (floorOrCostSupplied && !canViewOrEditCostPrice()) {
            throw new BusinessException(ProductErrorCodes.PRODUCT_COST_PRICE_FORBIDDEN);
        }
    }

    /**
     * 在写事务内加行锁校验目标产品分类存在且处于启用状态
     * （遵循“先锁父分类、再写子产品”的固定加锁顺序）。
     */
    ProductCategory lockAndValidateEnabledCategory(long categoryId) {
        ProductCategory category = categoryRepository.lockById(categoryId)
                .orElseThrow(() -> new BusinessException(ProductErrorCodes.CATEGORY_NOT_FOUND));
        if (!category.status().isEnabled()) {
            throw new BusinessException(ProductErrorCodes.CATEGORY_DISABLED_CANNOT_ASSIGN);
        }
        return category;
    }
}
