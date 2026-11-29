package com.codecodify.crm.core.modules.receipt.payment.adapter.web;

import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptCreateRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptIdRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptPageRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptPlanCreateRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptPlanPageRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptPlanUpdateRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptRejectRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.request.ReceiptUpdateRequest;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.response.ReceiptPageResponse;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.response.ReceiptPlanPageResponse;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.response.ReceiptPlanResponse;
import com.codecodify.crm.core.modules.receipt.payment.adapter.web.response.ReceiptResponse;
import com.codecodify.crm.core.modules.receipt.payment.application.ReceiptApplicationService;
import com.codecodify.crm.core.modules.receipt.support.web.binding.ReceiptHttpIds;
import com.codecodify.crm.core.modules.receipt.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.receipt.support.web.response.MutationResponse;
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
 * 外贸销售回款计划与回款单（防超收校验、到账汇率、银行手续费、财务/主管审批）管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/receipt")
@RequiredArgsConstructor
public class ReceiptController {

    private final ReceiptApplicationService receiptService;

    // ==================== 1. 分期回款计划接口 ====================

    @PostMapping("/plan/create")
    @PreAuthorize("@permission.hasPermission('receipt:plan:create')")
    public IdResponse createPlan(@Valid @RequestBody ReceiptPlanCreateRequest request) {
        return IdResponse.of(receiptService.createReceiptPlan(request.toCommand()));
    }

    @PutMapping("/plan/update")
    @PreAuthorize("@permission.hasPermission('receipt:plan:update')")
    public MutationResponse updatePlan(@Valid @RequestBody ReceiptPlanUpdateRequest request) {
        return MutationResponse.of(receiptService.updateReceiptPlan(request.toCommand()));
    }

    @DeleteMapping("/plan/delete")
    @PreAuthorize("@permission.hasPermission('receipt:plan:delete')")
    public MutationResponse deletePlan(@RequestParam("id") String id) {
        receiptService.deleteReceiptPlan(ReceiptHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/plan/get")
    @PreAuthorize("@permission.hasPermission('receipt:plan:query')")
    public ReceiptPlanResponse getPlan(@RequestParam("id") String id) {
        return ReceiptPlanResponse.from(
                receiptService.getReceiptPlan(ReceiptHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/plan/page")
    @PreAuthorize("@permission.hasPermission('receipt:plan:query')")
    public ReceiptPlanPageResponse pagePlans(ReceiptPlanPageRequest request) {
        var page = receiptService.getReceiptPlanPage(request == null ? null : request.toQuery());
        return new ReceiptPlanPageResponse(
                page.total(),
                page.items().stream().map(ReceiptPlanResponse::from).toList());
    }

    // ==================== 2. 销售回款单接口 ====================

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:create')")
    public IdResponse create(@Valid @RequestBody ReceiptCreateRequest request) {
        return IdResponse.of(receiptService.createReceipt(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:update')")
    public MutationResponse update(@Valid @RequestBody ReceiptUpdateRequest request) {
        return MutationResponse.of(receiptService.updateReceipt(request.toCommand()));
    }

    @PostMapping("/submit")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:submit')")
    public MutationResponse submit(@Valid @RequestBody ReceiptIdRequest request) {
        receiptService.submitReceipt(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/approve")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:approve')")
    public MutationResponse approve(@Valid @RequestBody ReceiptIdRequest request) {
        receiptService.approveReceipt(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/reject")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:approve')")
    public MutationResponse reject(@Valid @RequestBody ReceiptRejectRequest request) {
        receiptService.rejectReceipt(request.id(), request.rejectReason());
        return MutationResponse.OK;
    }

    @PostMapping("/withdraw")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:submit')")
    public MutationResponse withdraw(@Valid @RequestBody ReceiptIdRequest request) {
        receiptService.withdrawReceipt(request.id());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        receiptService.deleteReceipt(ReceiptHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:query')")
    public ReceiptResponse get(@RequestParam("id") String id) {
        return ReceiptResponse.from(
                receiptService.getReceipt(ReceiptHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('receipt:receipt:query')")
    public ReceiptPageResponse page(ReceiptPageRequest request) {
        var page = receiptService.getReceiptPage(request == null ? null : request.toQuery());
        return new ReceiptPageResponse(
                page.total(),
                page.items().stream().map(ReceiptResponse::from).toList());
    }
}
