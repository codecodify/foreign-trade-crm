package com.codecodify.crm.core.modules.customer.profile.adapter.web;

import com.codecodify.crm.core.common.annotation.OperateLog;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.binding.CustomerUpdateBinder;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.request.CustomerCreateRequest;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.request.CustomerCsvImportCommitRequest;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.request.CustomerPageRequest;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerCsvImportPreviewResponse;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerCsvImportResultResponse;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerPageResponse;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerResponse;
import com.codecodify.crm.core.modules.customer.profile.application.CustomerApplicationService;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerJsonObjectPatchReader;
import com.codecodify.crm.core.modules.customer.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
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
 * 客户公司档案管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer")
@RequiredArgsConstructor
public class CustomerController {

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final CustomerApplicationService customerService;
    private final CustomerUpdateBinder updateBinder;

    /** 新建私海客户（可同时附带首位主联系人）。 */
    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('customer:customer:create')")
    public IdResponse create(@Valid @RequestBody CustomerCreateRequest request) {
        return IdResponse.of(customerService.createCustomer(request.toCommand()));
    }

    /** 局部更新客户资料、分级、阶段、标签、下次联系时间。 */
    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('customer:customer:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        var command = updateBinder.bind(CustomerJsonObjectPatchReader.requireObjectBody(request));
        return MutationResponse.of(customerService.updateCustomer(command));
    }

    /** 逻辑删除客户（需无联系人、未成交、未锁定且具备写权限）。 */
    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('customer:customer:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        customerService.deleteCustomer(CustomerHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    /** 查询客户详情（含主联系人及当前用户对该客户的权限级别，主联系人敏感字段按权限输出）。 */
    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    @Masking(MaskingMode.BY_PERMISSION)
    public CustomerResponse get(@RequestParam("id") String id) {
        long targetId = CustomerHttpIds.parsePositive(id, "id");
        return CustomerResponse.from(customerService.getCustomerDetail(targetId));
    }

    /** 私海客户分页查询（支持场景切换：我负责的 / 我参与的 / 下属负责的 / 全部，列表强制打码）。 */
    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public CustomerPageResponse page(CustomerPageRequest request) {
        var page = customerService.getCustomerPage(request == null ? null : request.toQuery());
        return new CustomerPageResponse(
                page.total(),
                page.items().stream().map(CustomerResponse::from).toList());
    }

    /** 导出当前筛选范围内的私海客户与主联系人 CSV（敏感列调用 SensitiveFormatter 强制打码）。 */
    @GetMapping("/export")
    @PreAuthorize("@permission.hasPermission('customer:customer:export')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    @OperateLog(module = "customer", type = "export", action = "export")
    public ResponseEntity<byte[]> export(CustomerPageRequest request) {
        String csv = customerService.exportCustomersCsv(request == null ? null : request.toQuery());
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"customers.csv\"")
                .body(csv.getBytes(StandardCharsets.UTF_8));
    }

    /** 下载客户批量导入 CSV 模板（UTF-8 BOM）。 */
    @GetMapping("/import/template")
    @PreAuthorize("@permission.hasPermission('customer:customer:import')")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"customer-import-template.csv\"")
                .body(customerService.downloadCsvImportTemplate());
    }

    /** 解析并预校验上传的客户 CSV 文件。 */
    @PostMapping("/import/preview")
    @PreAuthorize("@permission.hasPermission('customer:customer:import')")
    public CustomerCsvImportPreviewResponse previewImport(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidParameterException("请先选择需要导入的 CSV 文件");
        }
        try {
            return CustomerCsvImportPreviewResponse.from(customerService.previewCsvImport(file.getBytes()));
        } catch (IOException ex) {
            throw new InvalidParameterException("读取上传 CSV 文件失败：" + ex.getMessage());
        }
    }

    /** 提交确认导入的客户记录。 */
    @PostMapping("/import/commit")
    @PreAuthorize("@permission.hasPermission('customer:customer:import')")
    @OperateLog(module = "customer", type = "import", action = "import")
    public CustomerCsvImportResultResponse commitImport(@Valid @RequestBody CustomerCsvImportCommitRequest request) {
        return CustomerCsvImportResultResponse.from(customerService.commitCsvImport(request.toCommand()));
    }
}
