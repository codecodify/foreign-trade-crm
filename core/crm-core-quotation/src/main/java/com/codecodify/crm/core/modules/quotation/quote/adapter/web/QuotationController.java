package com.codecodify.crm.core.modules.quotation.quote.adapter.web;

import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationConvertToPiRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationCreateRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationIdRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationPageRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationRejectRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.request.QuotationUpdateRequest;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.response.QuotationConvertToPiResponse;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.response.QuotationPageResponse;
import com.codecodify.crm.core.modules.quotation.quote.adapter.web.response.QuotationResponse;
import com.codecodify.crm.core.modules.quotation.quote.application.QuotationApplicationService;
import com.codecodify.crm.core.modules.quotation.support.web.binding.QuotationHttpIds;
import com.codecodify.crm.core.modules.quotation.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.quotation.support.web.response.MutationResponse;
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

/**
 * 外贸报价单、底价审批与形式发票（PI）管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/quotation")
@RequiredArgsConstructor
public class QuotationController {

    private final QuotationApplicationService quotationService;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:create')")
    public IdResponse create(@Valid @RequestBody QuotationCreateRequest request) {
        return IdResponse.of(quotationService.createQuotation(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:update')")
    public MutationResponse update(@Valid @RequestBody QuotationUpdateRequest request) {
        return MutationResponse.of(quotationService.updateQuotation(request.toCommand()));
    }

    @PostMapping("/submit")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:submit')")
    public MutationResponse submit(@Valid @RequestBody QuotationIdRequest request) {
        quotationService.submitQuotation(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/approve")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:approve')")
    public MutationResponse approve(@Valid @RequestBody QuotationIdRequest request) {
        quotationService.approveQuotation(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/reject")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:approve')")
    public MutationResponse reject(@Valid @RequestBody QuotationRejectRequest request) {
        quotationService.rejectQuotation(request.id(), request.rejectReason());
        return MutationResponse.OK;
    }

    @PostMapping("/withdraw")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:submit')")
    public MutationResponse withdraw(@Valid @RequestBody QuotationIdRequest request) {
        quotationService.withdrawQuotation(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/send")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:send')")
    public MutationResponse send(@Valid @RequestBody QuotationIdRequest request) {
        quotationService.sendQuotation(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/confirm")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:confirm')")
    public MutationResponse confirm(@Valid @RequestBody QuotationIdRequest request) {
        quotationService.confirmQuotation(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/convert-to-pi")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:convert-pi')")
    public QuotationConvertToPiResponse convertToPi(@Valid @RequestBody QuotationConvertToPiRequest request) {
        String piNo = quotationService.convertToPi(request.id(), request.piNo());
        return QuotationConvertToPiResponse.of(request.id(), piNo);
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        quotationService.deleteQuotation(QuotationHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:query')")
    public QuotationResponse get(@RequestParam("id") String id) {
        return QuotationResponse.from(
                quotationService.getQuotation(QuotationHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('quotation:quotation:query')")
    public QuotationPageResponse page(QuotationPageRequest request) {
        var page = quotationService.getQuotationPage(request == null ? null : request.toQuery());
        return new QuotationPageResponse(
                page.total(),
                page.items().stream().map(QuotationResponse::from).toList());
    }
}
