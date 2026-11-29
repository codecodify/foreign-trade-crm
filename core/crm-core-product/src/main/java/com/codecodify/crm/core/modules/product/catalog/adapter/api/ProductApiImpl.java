package com.codecodify.crm.core.modules.product.catalog.adapter.api;

import com.codecodify.crm.core.modules.product.api.ProductApi;
import com.codecodify.crm.core.modules.product.api.dto.ProductCategoryDto;
import com.codecodify.crm.core.modules.product.api.dto.ProductDto;
import com.codecodify.crm.core.modules.product.api.dto.ProductPriceTierDto;
import com.codecodify.crm.core.modules.product.api.dto.QuotePriceEvaluationDto;
import com.codecodify.crm.core.modules.product.catalog.application.ProductApplicationService;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceEvaluationView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductPriceTierView;
import com.codecodify.crm.core.modules.product.catalog.application.dto.ProductView;
import com.codecodify.crm.core.modules.product.category.application.ProductCategoryApplicationService;
import com.codecodify.crm.core.modules.product.category.application.dto.ProductCategoryView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Product 对外公开 Java 接口实现，仅调用本模块应用服务与 DTO。
 */
@Service
@RequiredArgsConstructor
public class ProductApiImpl implements ProductApi {

    private final ProductApplicationService productService;
    private final ProductCategoryApplicationService categoryService;

    @Override
    public Optional<ProductDto> getProduct(long id) {
        return productService.getProductRaw(id).map(ProductApiImpl::toProductDto);
    }

    @Override
    public Map<Long, ProductDto> lockProducts(Collection<Long> productIds) {
        Map<Long, ProductDto> lockedProducts = new LinkedHashMap<>();
        productService.lockProductsRaw(productIds)
                .forEach((productId, view) -> lockedProducts.put(productId, toProductDto(view)));
        return Map.copyOf(lockedProducts);
    }

    @Override
    public List<ProductDto> getProducts(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        return List.copyOf(productService.getProductsRaw(ids).stream()
                .map(ProductApiImpl::toProductDto)
                .toList());
    }

    @Override
    public Optional<ProductDto> getProductBySku(String sku) {
        return productService.getProductBySkuRaw(sku).map(ProductApiImpl::toProductDto);
    }

    @Override
    public Optional<ProductCategoryDto> getCategory(long categoryId) {
        return categoryService.getCategoryRaw(categoryId).map(ProductApiImpl::toCategoryDto);
    }

    @Override
    public Optional<Long> resolveCategoryOwnerUserId(long categoryId) {
        return categoryService.resolveCategoryOwnerUserId(categoryId);
    }

    @Override
    public QuotePriceEvaluationDto evaluateQuotePrice(
            long productId,
            int quantity,
            BigDecimal quotedUnitPrice) {
        ProductPriceEvaluationView eval =
                productService.evaluateQuotePrice(productId, quantity, quotedUnitPrice);
        return new QuotePriceEvaluationDto(
                eval.productId(),
                eval.sku(),
                eval.currency(),
                eval.quantity(),
                eval.moq(),
                eval.belowMoq(),
                eval.recommendedUnitPrice(),
                eval.quotedUnitPrice(),
                eval.belowFloorPrice());
    }

    private static ProductDto toProductDto(ProductView view) {
        List<ProductPriceTierDto> tiers = view.priceTiers().stream()
                .map(ProductApiImpl::toTierDto)
                .toList();
        return new ProductDto(
                view.id(),
                view.sku(),
                view.name(),
                view.nameEn(),
                view.categoryId(),
                view.unit(),
                view.moq(),
                view.spec(),
                view.hsCode(),
                view.currency(),
                view.basePrice(),
                view.floorPrice(),
                view.costPrice(),
                view.status(),
                view.remark(),
                tiers,
                view.createTime());
    }

    private static ProductPriceTierDto toTierDto(ProductPriceTierView tier) {
        return new ProductPriceTierDto(
                tier.id(),
                tier.productId(),
                tier.minQuantity(),
                tier.maxQuantity(),
                tier.unitPrice());
    }

    private static ProductCategoryDto toCategoryDto(ProductCategoryView view) {
        return new ProductCategoryDto(
                view.id(),
                view.parentId(),
                view.ancestors(),
                view.name(),
                view.code(),
                view.ownerUserId(),
                view.sort(),
                view.status());
    }
}
