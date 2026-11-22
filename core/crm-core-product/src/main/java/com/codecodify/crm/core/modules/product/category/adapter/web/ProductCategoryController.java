package com.codecodify.crm.core.modules.product.category.adapter.web;

import com.codecodify.crm.core.modules.product.category.adapter.web.binding.ProductCategoryUpdateBinder;
import com.codecodify.crm.core.modules.product.category.adapter.web.request.ProductCategoryCreateRequest;
import com.codecodify.crm.core.modules.product.category.adapter.web.request.ProductCategoryTreeRequest;
import com.codecodify.crm.core.modules.product.category.adapter.web.response.ProductCategoryResponse;
import com.codecodify.crm.core.modules.product.category.adapter.web.response.ProductCategoryTreeNodeResponse;
import com.codecodify.crm.core.modules.product.category.application.ProductCategoryApplicationService;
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

import java.util.List;

/**
 * 产品分类管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/product/category")
@RequiredArgsConstructor
public class ProductCategoryController {

    private final ProductCategoryApplicationService categoryService;
    private final ProductCategoryUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('product:category:create')")
    public IdResponse create(@Valid @RequestBody ProductCategoryCreateRequest request) {
        return IdResponse.of(categoryService.createCategory(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('product:category:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(categoryService.updateCategory(updateBinder.bind(request)));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('product:category:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        categoryService.deleteCategory(ProductHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('product:category:query')")
    public ProductCategoryResponse get(@RequestParam("id") String id) {
        return ProductCategoryResponse.from(
                categoryService.getCategory(ProductHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/tree")
    @PreAuthorize("@permission.hasPermission('product:category:query')")
    public List<ProductCategoryTreeNodeResponse> tree(ProductCategoryTreeRequest request) {
        Integer status = request == null ? null : request.status();
        return categoryService.getCategoryTree(status).stream()
                .map(ProductCategoryTreeNodeResponse::from)
                .toList();
    }
}
