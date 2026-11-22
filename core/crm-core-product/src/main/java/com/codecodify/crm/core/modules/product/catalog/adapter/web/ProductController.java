package com.codecodify.crm.core.modules.product.catalog.adapter.web;

import com.codecodify.crm.core.modules.product.catalog.adapter.web.binding.ProductUpdateBinder;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductCreateRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductEvaluatePriceRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductPageRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductReplacePriceTiersRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductPageResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductPriceEvaluationResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductResponse;
import com.codecodify.crm.core.modules.product.catalog.application.ProductApplicationService;
import com.codecodify.crm.core.modules.product.support.web.binding.ProductHttpIds;
import com.codecodify.crm.core.modules.product.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.product.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

/**
 * 外贸产品档案与数量价格阶梯管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/product")
@RequiredArgsConstructor
public class ProductController {

    private final ProductApplicationService productService;
    private final ProductUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('product:product:create')")
    public IdResponse create(@Valid @RequestBody ProductCreateRequest request) {
        return IdResponse.of(productService.createProduct(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('product:product:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(productService.updateProduct(updateBinder.bind(request)));
    }

    @PutMapping("/replace-price-tiers")
    @PreAuthorize("@permission.hasPermission('product:product:update')")
    public MutationResponse replacePriceTiers(@Valid @RequestBody ProductReplacePriceTiersRequest request) {
        productService.replacePriceTiers(request.productId(), request.toTierCommands());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('product:product:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        productService.deleteProduct(ProductHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('product:product:query')")
    public ProductResponse get(@RequestParam("id") String id) {
        return ProductResponse.from(
                productService.getProduct(ProductHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('product:product:query')")
    public ProductPageResponse page(ProductPageRequest request) {
        var page = productService.getProductPage(request == null ? null : request.toQuery());
        return new ProductPageResponse(
                page.total(),
                page.items().stream().map(ProductResponse::from).toList());
    }

    @PostMapping("/evaluate-price")
    @PreAuthorize("@permission.hasPermission('product:product:query')")
    public ProductPriceEvaluationResponse evaluatePrice(@Valid @RequestBody ProductEvaluatePriceRequest request) {
        return ProductPriceEvaluationResponse.from(
                productService.evaluateQuotePrice(
                        request.productId(),
                        request.quantity(),
                        request.quotedUnitPrice()));
    }
}
