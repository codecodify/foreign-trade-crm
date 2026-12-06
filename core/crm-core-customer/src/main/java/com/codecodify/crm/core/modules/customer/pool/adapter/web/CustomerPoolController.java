package com.codecodify.crm.core.modules.customer.pool.adapter.web;

import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerLockRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerPoolAssignRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerPoolClaimRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerPoolPageRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.request.CustomerPoolPutBackRequest;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.response.CustomerOwnerRecordResponse;
import com.codecodify.crm.core.modules.customer.pool.adapter.web.response.PoolRecycleResponse;
import com.codecodify.crm.core.modules.customer.pool.application.CustomerPoolService;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.ContactResponse;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerPageResponse;
import com.codecodify.crm.core.modules.customer.profile.adapter.web.response.CustomerResponse;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerSceneType;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;
import com.codecodify.crm.core.modules.customer.support.web.response.MutationResponse;
import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 客户公海与私海流转、客户锁定与归属变更流水 HTTP 接口。
 */
@RestController
@RequestMapping("/admin-api/customer")
@RequiredArgsConstructor
public class CustomerPoolController {

    private final CustomerPoolService poolService;

    @GetMapping("/pool/page")
    @PreAuthorize("@permission.hasPermission('customer:pool:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public CustomerPageResponse getPoolPage(
            @Valid @ModelAttribute CustomerPoolPageRequest request) {
        var page = poolService.getPoolCustomerPage(toPageQuery(request));
        return new CustomerPageResponse(
                page.total(),
                page.items().stream().map(CustomerResponse::from).toList());
    }

    @GetMapping("/pool/get")
    @PreAuthorize("@permission.hasPermission('customer:pool:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public PoolCustomerDetail getPoolCustomer(
            @RequestParam(value = "id", required = false) String id) {
        long customerId = CustomerHttpIds.parsePositive(id, "id");
        var customer = CustomerResponse.from(poolService.getPoolCustomer(customerId));
        var contacts = poolService.listPoolCustomerContacts(customerId).stream()
                .map(ContactResponse::from)
                .toList();
        var ownerRecords = poolService.listPoolCustomerOwnerRecords(customerId).stream()
                .map(CustomerOwnerRecordResponse::from)
                .toList();
        return new PoolCustomerDetail(customer, contacts, ownerRecords);
    }

    @PostMapping("/pool/claim")
    @PreAuthorize("@permission.hasPermission('customer:pool:claim')")
    public MutationResponse claimCustomer(@Valid @RequestBody CustomerPoolClaimRequest request) {
        poolService.claimCustomer(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/pool/assign")
    @PreAuthorize("@permission.hasPermission('customer:pool:assign')")
    public MutationResponse assignCustomer(@Valid @RequestBody CustomerPoolAssignRequest request) {
        poolService.assignCustomer(request.toCommand());
        return MutationResponse.OK;
    }

    @PostMapping("/pool/put-back")
    @PreAuthorize("@permission.hasPermission('customer:pool:put-back')")
    public MutationResponse putBackToPool(@Valid @RequestBody CustomerPoolPutBackRequest request) {
        poolService.putBackToPool(request.toCommand());
        return MutationResponse.OK;
    }

    /** 管理员手动立即执行一轮公海超时客户回收。 */
    @PostMapping("/pool/recycle-now")
    @PreAuthorize("@permission.hasPermission('customer:pool-config:update')")
    public PoolRecycleResponse recycleNow() {
        return new PoolRecycleResponse(poolService.recycleExpiredCustomersNow());
    }

    @PutMapping("/lock")
    @PreAuthorize("@permission.hasPermission('customer:customer:lock')")
    public MutationResponse lockCustomer(@Valid @RequestBody CustomerLockRequest request) {
        poolService.lockCustomer(request.customerId());
        return MutationResponse.OK;
    }

    @PutMapping("/unlock")
    @PreAuthorize("@permission.hasPermission('customer:customer:lock')")
    public MutationResponse unlockCustomer(@Valid @RequestBody CustomerLockRequest request) {
        poolService.unlockCustomer(request.customerId());
        return MutationResponse.OK;
    }

    @GetMapping("/pool/expiring-page")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    @Masking(MaskingMode.ALWAYS_MASKED)
    public CustomerPageResponse getExpiringPage(
            @Valid @ModelAttribute CustomerPoolPageRequest request) {
        var page = poolService.getExpiringCustomerPage(toPageQuery(request));
        return new CustomerPageResponse(
                page.total(),
                page.items().stream().map(CustomerResponse::from).toList());
    }

    @GetMapping("/owner-record/list")
    @PreAuthorize("@permission.hasPermission('customer:customer:query')")
    public List<CustomerOwnerRecordResponse> listOwnerRecords(
            @RequestParam(value = "customerId", required = false) String customerId) {
        long parsedId = CustomerHttpIds.parsePositive(customerId, "customerId");
        return poolService.listOwnerRecords(parsedId).stream()
                .map(CustomerOwnerRecordResponse::from)
                .toList();
    }

    private static CustomerPageQuery toPageQuery(CustomerPoolPageRequest request) {
        if (request == null) {
            return CustomerPageQuery.defaultQuery();
        }
        return new CustomerPageQuery(
                request.resolvedPageNo(),
                request.resolvedPageSize(),
                CustomerSceneType.ALL,
                request.keyword(),
                request.level(),
                request.stage(),
                request.countryCode(),
                request.source(),
                null,
                null,
                null,
                null);
    }

    /** 公海客户详情视图（含客户档案、强制打码的联系人列表及归属变更历史）。 */
    public record PoolCustomerDetail(
            CustomerResponse customer,
            List<ContactResponse> contacts,
            List<CustomerOwnerRecordResponse> ownerRecords) {
    }
}
