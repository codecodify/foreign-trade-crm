package com.codecodify.crm.core.modules.order.contract.adapter.web;

import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderAdvanceStatusRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderCancelRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderCreateFromQuotationRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderCreateRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderIdRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderPageRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderRejectRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderTransferRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.request.OrderUpdateRequest;
import com.codecodify.crm.core.modules.order.contract.adapter.web.response.OrderPageResponse;
import com.codecodify.crm.core.modules.order.contract.adapter.web.response.OrderResponse;
import com.codecodify.crm.core.modules.order.contract.application.OrderApplicationService;
import com.codecodify.crm.core.modules.order.support.web.binding.OrderHttpIds;
import com.codecodify.crm.core.modules.order.support.web.response.IdResponse;
import com.codecodify.crm.core.modules.order.support.web.response.MutationResponse;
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
 * 外贸销售订单与合同（建单、报价单转订单、审批、确认锁定、履约流转、取消、转移）管理 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/order")
@RequiredArgsConstructor
public class OrderController {

    private final OrderApplicationService orderService;

    @PostMapping("/create")
    @PreAuthorize("@permission.hasPermission('order:order:create')")
    public IdResponse create(@Valid @RequestBody OrderCreateRequest request) {
        return IdResponse.of(orderService.createOrder(request.toCommand()));
    }

    @PostMapping("/create-from-quotation")
    @PreAuthorize("@permission.hasPermission('order:order:create')")
    public IdResponse createFromQuotation(@Valid @RequestBody OrderCreateFromQuotationRequest request) {
        return IdResponse.of(orderService.createOrderFromQuotation(request.toCommand()));
    }

    @PutMapping("/update")
    @PreAuthorize("@permission.hasPermission('order:order:update')")
    public MutationResponse update(@Valid @RequestBody OrderUpdateRequest request) {
        return MutationResponse.of(orderService.updateOrder(request.toCommand()));
    }

    @PostMapping("/submit")
    @PreAuthorize("@permission.hasPermission('order:order:submit')")
    public MutationResponse submit(@Valid @RequestBody OrderIdRequest request) {
        orderService.submitOrder(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/approve")
    @PreAuthorize("@permission.hasPermission('order:order:approve')")
    public MutationResponse approve(@Valid @RequestBody OrderIdRequest request) {
        orderService.approveOrder(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/reject")
    @PreAuthorize("@permission.hasPermission('order:order:approve')")
    public MutationResponse reject(@Valid @RequestBody OrderRejectRequest request) {
        orderService.rejectOrder(request.id(), request.rejectReason());
        return MutationResponse.OK;
    }

    @PostMapping("/withdraw")
    @PreAuthorize("@permission.hasPermission('order:order:submit')")
    public MutationResponse withdraw(@Valid @RequestBody OrderIdRequest request) {
        orderService.withdrawOrder(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/confirm")
    @PreAuthorize("@permission.hasPermission('order:order:confirm')")
    public MutationResponse confirm(@Valid @RequestBody OrderIdRequest request) {
        orderService.confirmOrder(request.id());
        return MutationResponse.OK;
    }

    @PostMapping("/advance-status")
    @PreAuthorize("@permission.hasPermission('order:order:advance-status')")
    public MutationResponse advanceStatus(@Valid @RequestBody OrderAdvanceStatusRequest request) {
        orderService.advanceFulfillmentStatus(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/cancel")
    @PreAuthorize("@permission.hasPermission('order:order:cancel')")
    public MutationResponse cancel(@Valid @RequestBody OrderCancelRequest request) {
        orderService.cancelOrder(request.id(), request.cancelReason());
        return MutationResponse.OK;
    }

    @PostMapping("/transfer")
    @PreAuthorize("@permission.hasPermission('order:order:transfer')")
    public MutationResponse transfer(@Valid @RequestBody OrderTransferRequest request) {
        orderService.transferOrder(request.toCommand());
        return MutationResponse.OK;
    }

    @DeleteMapping("/delete")
    @PreAuthorize("@permission.hasPermission('order:order:delete')")
    public MutationResponse delete(@RequestParam("id") String id) {
        orderService.deleteOrder(OrderHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }

    @GetMapping("/get")
    @PreAuthorize("@permission.hasPermission('order:order:query')")
    public OrderResponse get(@RequestParam("id") String id) {
        return OrderResponse.from(
                orderService.getOrder(OrderHttpIds.parsePositive(id, "id")));
    }

    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('order:order:query')")
    public OrderPageResponse page(OrderPageRequest request) {
        var page = orderService.getOrderPage(request == null ? null : request.toQuery());
        return new OrderPageResponse(
                page.total(),
                page.items().stream().map(OrderResponse::from).toList());
    }
}
