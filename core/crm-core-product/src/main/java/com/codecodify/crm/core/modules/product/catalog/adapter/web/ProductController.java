package com.codecodify.crm.core.modules.product.catalog.adapter.web;

import com.codecodify.crm.core.common.annotation.OperateLog;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.binding.ProductUpdateBinder;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductCreateRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductCsvImportCommitRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductEvaluatePriceRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductPageRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.request.ProductReplacePriceTiersRequest;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductCsvImportPreviewResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductCsvImportResultResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductPageResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductPriceEvaluationResponse;
import com.codecodify.crm.core.modules.product.catalog.adapter.web.response.ProductResponse;
import com.codecodify.crm.core.modules.product.catalog.application.ProductApplicationService;
import com.codecodify.crm.core.modules.product.support.web.binding.ProductHttpIds;
import com.codecodify.crm.core.modules.product.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.product.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.JsonNode;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

/**
 * 外贸产品档案与数量价格阶梯管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/product")
@RequiredArgsConstructor
public class ProductController {

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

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

    /** 下载产品批量导入 CSV 模板（UTF-8 BOM）。 */
    @GetMapping("/import/template")
    @PreAuthorize("@permission.hasPermission('product:product:import')")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"product-import-template.csv\"")
                .body(productService.downloadCsvImportTemplate());
    }

    /** 解析并预校验上传的产品 CSV 文件。 */
    @PostMapping("/import/preview")
    @PreAuthorize("@permission.hasPermission('product:product:import')")
    public ProductCsvImportPreviewResponse previewImport(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidParameterException("请先选择需要导入的 CSV 文件");
        }
        try {
            return ProductCsvImportPreviewResponse.from(productService.previewCsvImport(file.getBytes()));
        } catch (IOException ex) {
            throw new InvalidParameterException("读取上传 CSV 文件失败：" + ex.getMessage());
        }
    }

    /** 提交确认导入的产品记录。 */
    @PostMapping("/import/commit")
    @PreAuthorize("@permission.hasPermission('product:product:import')")
    @OperateLog(module = "product", type = "import", action = "import")
    public ProductCsvImportResultResponse commitImport(@Valid @RequestBody ProductCsvImportCommitRequest request) {
        return ProductCsvImportResultResponse.from(productService.commitCsvImport(request.toCommand()));
    }
}
