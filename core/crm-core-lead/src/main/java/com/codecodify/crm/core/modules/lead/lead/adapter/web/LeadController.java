package com.codecodify.crm.core.modules.lead.lead.adapter.web;

import com.codecodify.crm.core.common.annotation.OperateLog;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.binding.LeadUpdateBinder;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadCreateRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadCsvImportCommitRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadDisqualifyRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadPageRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadReopenRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadTransferRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.request.LeadTransformRequest;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadCsvImportPreviewResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadCsvImportResultResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadDuplicateMatchResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadPageResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadResponse;
import com.codecodify.crm.core.modules.lead.lead.adapter.web.response.LeadTransformResponse;
import com.codecodify.crm.core.modules.lead.lead.application.LeadApplicationService;
import com.codecodify.crm.core.modules.lead.support.web.binding.LeadHttpIds;
import com.codecodify.crm.core.modules.lead.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.lead.support.web.response.MutationResponse;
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
import java.util.List;

/**
 * 外贸线索管理与转化 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/lead")
@RequiredArgsConstructor
public class LeadController {

    private static final MediaType CSV_UTF8 = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final LeadApplicationService leadService;
    private final LeadUpdateBinder updateBinder;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('lead:lead:create')")
    public IdResponse create(@Valid @RequestBody LeadCreateRequest request) {
        return IdResponse.of(leadService.createLead(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('lead:lead:update')")
    public MutationResponse update(@RequestBody JsonNode request) {
        return MutationResponse.of(leadService.updateLead(updateBinder.bind(request)));
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('lead:lead:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        leadService.deleteLead(LeadHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public LeadResponse get(@RequestParam("id") String id) {
        return LeadResponse.from(
                leadService.getLead(LeadHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public LeadPageResponse page(LeadPageRequest request) {
        var page = leadService.getLeadPage(request == null ? null : request.toQuery());
        return new LeadPageResponse(
                page.total(),
                page.items().stream().map(LeadResponse::from).toList());
    }

    @GetMapping("/check-duplicates")
    @PreAuthorize("@permission.hasPermission('lead:lead:query')")
    public List<LeadDuplicateMatchResponse> checkDuplicates(@RequestParam("id") String id) {
        return leadService.checkDuplicatesForLead(LeadHttpIds.parsePositive(id, "id")).stream()
                .map(LeadDuplicateMatchResponse::from)
                .toList();
    }

    @PostMapping("/transform")
    @PreAuthorize("@permission.hasPermission('lead:lead:transform')")
    public LeadTransformResponse transform(@Valid @RequestBody LeadTransformRequest request) {
        return LeadTransformResponse.from(leadService.transformLead(request.toCommand()));
    }

    @PostMapping("/disqualify")
    @PreAuthorize("@permission.hasPermission('lead:lead:disqualify')")
    public MutationResponse disqualify(@Valid @RequestBody LeadDisqualifyRequest request) {
        leadService.disqualifyLead(request.id(), request.disqualifyReason());
        return MutationResponse.OK;
    }

    @PostMapping("/reopen")
    @PreAuthorize("@permission.hasPermission('lead:lead:reopen')")
    public MutationResponse reopen(@Valid @RequestBody LeadReopenRequest request) {
        leadService.reopenLead(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/transfer")
    @PreAuthorize("@permission.hasPermission('lead:lead:transfer')")
    public MutationResponse transfer(@Valid @RequestBody LeadTransferRequest request) {
        leadService.transferLead(request.id(), request.targetOwnerUserId());
        return MutationResponse.OK;
    }

    /** 下载线索批量导入 CSV 模板（UTF-8 BOM）。 */
    @GetMapping("/import/template")
    @PreAuthorize("@permission.hasPermission('lead:lead:import')")
    public ResponseEntity<byte[]> downloadImportTemplate() {
        return ResponseEntity.ok()
                .contentType(CSV_UTF8)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"lead-import-template.csv\"")
                .body(leadService.downloadCsvImportTemplate());
    }

    /** 解析并预校验上传的线索 CSV 文件。 */
    @PostMapping("/import/preview")
    @PreAuthorize("@permission.hasPermission('lead:lead:import')")
    public LeadCsvImportPreviewResponse previewImport(@RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new InvalidParameterException("请先选择需要导入的 CSV 文件");
        }
        try {
            return LeadCsvImportPreviewResponse.from(leadService.previewCsvImport(file.getBytes()));
        } catch (IOException ex) {
            throw new InvalidParameterException("读取上传 CSV 文件失败：" + ex.getMessage());
        }
    }

    /** 提交确认导入的线索记录。 */
    @PostMapping("/import/commit")
    @PreAuthorize("@permission.hasPermission('lead:lead:import')")
    @OperateLog(module = "lead", type = "import", action = "import")
    public LeadCsvImportResultResponse commitImport(@Valid @RequestBody LeadCsvImportCommitRequest request) {
        return LeadCsvImportResultResponse.from(leadService.commitCsvImport(request.toCommand()));
    }
}
