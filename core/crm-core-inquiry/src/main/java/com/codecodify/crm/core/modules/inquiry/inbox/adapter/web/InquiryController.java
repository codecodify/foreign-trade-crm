package com.codecodify.crm.core.modules.inquiry.inbox.adapter.web;

import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryAssignRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryClaimRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryClassifyRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryConvertToLeadRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryCreateRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryIgnoreRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryLinkCustomerRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryPageRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryReplyRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryRestoreRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.request.InquiryUnlinkRequest;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response.InquiryConvertToLeadResponse;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response.InquiryPageResponse;
import com.codecodify.crm.core.modules.inquiry.inbox.adapter.web.response.InquiryResponse;
import com.codecodify.crm.core.modules.inquiry.inbox.application.InquiryApplicationService;
import com.codecodify.crm.core.modules.inquiry.support.web.binding.InquiryHttpIds;
import com.codecodify.crm.core.modules.inquiry.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.inquiry.support.web.response.MutationResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 外贸询盘收件箱、分级与自动分配管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/inquiry")
@RequiredArgsConstructor
public class InquiryController {

    private final InquiryApplicationService inquiryService;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:create')")
    public IdResponse create(@Valid @RequestBody InquiryCreateRequest request) {
        return IdResponse.of(inquiryService.createInquiry(request.toCommand()));
    }

    @PostMapping("/classify")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:classify')")
    public MutationResponse classify(@Valid @RequestBody InquiryClassifyRequest request) {
        inquiryService.classifyInquiry(request.id(), request.grade(), request.gradeReason());
        return MutationResponse.OK;
    }

    @PostMapping("/assign")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:assign')")
    public MutationResponse assign(@Valid @RequestBody InquiryAssignRequest request) {
        inquiryService.assignInquiry(request.id(), request.targetOwnerUserId());
        return MutationResponse.OK;
    }

    @PostMapping("/claim")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:claim')")
    public MutationResponse claim(@Valid @RequestBody InquiryClaimRequest request) {
        inquiryService.claimInquiry(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/reply")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:reply')")
    public MutationResponse reply(@Valid @RequestBody InquiryReplyRequest request) {
        inquiryService.recordFirstReply(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/convert-to-lead")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:convert')")
    public InquiryConvertToLeadResponse convertToLead(@Valid @RequestBody InquiryConvertToLeadRequest request) {
        long leadId = inquiryService.convertToLead(request.id());
        return InquiryConvertToLeadResponse.of(request.id(), leadId);
    }

    @PostMapping("/link-customer")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:convert')")
    public MutationResponse linkCustomer(@Valid @RequestBody InquiryLinkCustomerRequest request) {
        inquiryService.linkToCustomer(request.id(), request.customerId());
        return MutationResponse.OK;
    }

    @PostMapping("/unlink")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:unlink')")
    public MutationResponse unlink(@Valid @RequestBody InquiryUnlinkRequest request) {
        inquiryService.unlinkInquiry(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/ignore")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:ignore')")
    public MutationResponse ignore(@Valid @RequestBody InquiryIgnoreRequest request) {
        inquiryService.ignoreInquiry(request.id(), request.ignoreReason());
        return MutationResponse.OK;
    }

    @PostMapping("/restore")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:restore')")
    public MutationResponse restore(@Valid @RequestBody InquiryRestoreRequest request) {
        inquiryService.restoreInquiry(request.id());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        inquiryService.deleteInquiry(InquiryHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:query')")
    public InquiryResponse get(@RequestParam("id") String id) {
        return InquiryResponse.from(
                inquiryService.getInquiry(InquiryHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('inquiry:inquiry:query')")
    public InquiryPageResponse page(InquiryPageRequest request) {
        var page = inquiryService.getInquiryPage(request == null ? null : request.toQuery());
        return new InquiryPageResponse(
                page.total(),
                page.items().stream().map(InquiryResponse::from).toList());
    }
}
