package com.codecodify.crm.core.modules.receipt.payment.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.order.api.OrderApi;
import com.codecodify.crm.core.modules.order.api.dto.OrderDto;
import com.codecodify.crm.core.modules.receipt.ReceiptErrorCodes;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptPlanView;
import com.codecodify.crm.core.modules.receipt.payment.application.dto.ReceiptView;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.Receipt;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptAmounts;
import com.codecodify.crm.core.modules.receipt.payment.domain.model.ReceiptPlan;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 外贸回款与回款计划权限、归属负责人及关联客户/销售订单加锁校验守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class ReceiptAccessAuthorizer {

    static final String BIZ_TYPE_RECEIPT = "receipt";
    static final String BIZ_TYPE_RECEIPT_PLAN = "receipt_plan";
    static final int ENABLED_STATUS = 0;
    private static final int ORDER_APPROVED_STATUS = 2;
    private static final int ORDER_CANCELLED_FULFILLMENT_STATUS = 6;

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CustomerApi customerApi;
    private final OrderApi orderApi;
    private final DataPermissionApi dataPermissionApi;

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }

    long currentOperatorUserId() {
        return currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .map(LoginUser::id)
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    OwnerAssignment resolveAndValidateOwner(Long requestedOwnerUserId) {
        if (requestedOwnerUserId != null) {
            return validateActiveOwner(requestedOwnerUserId);
        }
        return validateActiveOwner(currentOperatorUserId());
    }

    OwnerAssignment validateActiveOwner(long ownerUserId) {
        UserDto user = userApi.getUser(ownerUserId)
                .filter(u -> u.status() == ENABLED_STATUS && u.deptId() != null)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_OWNER_INVALID));
        DeptDto dept = deptApi.getDept(user.deptId())
                .filter(d -> d.status() == ENABLED_STATUS)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_OWNER_INVALID));
        return new OwnerAssignment(user.id(), dept.id());
    }

    /** 在当前写事务内对客户行加排他锁，并校验客户存在且处于私海。 */
    CustomerDto lockPrivateCustomer(long customerId) {
        CustomerDto customer = customerApi.lockCustomer(customerId)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_CUSTOMER_IN_POOL));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_CUSTOMER_IN_POOL);
        }
        return customer;
    }

    /**
     * 在当前写事务内对销售订单行加排他锁，并校验：
     * 1. 订单存在且未删除；
     * 2. 订单归属于指定客户；
     * 3. 订单已审批通过（{@code approvalStatus == 2}）且未取消（{@code fulfillmentStatus != 6}）；
     * 4. 若请求指定了币种，必须与订单结算币种一致。
     */
    OrderDto lockAndValidateApprovedOrder(long customerId, long orderId, String requestedCurrency) {
        OrderDto order = orderApi.lockOrder(orderId)
                .orElseThrow(() -> new BusinessException(ReceiptErrorCodes.RECEIPT_ORDER_NOT_APPROVED));
        if (order.customerId() != customerId) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_ORDER_CUSTOMER_MISMATCH);
        }
        if (order.approvalStatus() != ORDER_APPROVED_STATUS
                || order.fulfillmentStatus() == ORDER_CANCELLED_FULFILLMENT_STATUS) {
            throw new BusinessException(ReceiptErrorCodes.RECEIPT_ORDER_NOT_APPROVED);
        }
        if (requestedCurrency != null && !requestedCurrency.isBlank()) {
            String normalized = ReceiptAmounts.normalizeCurrency(requestedCurrency);
            if (!normalized.equalsIgnoreCase(order.currency())) {
                throw new BusinessException(ReceiptErrorCodes.RECEIPT_CURRENCY_MISMATCH);
            }
        }
        return order;
    }

    void checkPlanReadable(ReceiptPlanView plan, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_RECEIPT_PLAN,
                        plan.id(),
                        plan.ownerUserId(),
                        plan.deptId()),
                requiredPermission);
    }

    void checkPlanWritable(ReceiptPlan plan, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_RECEIPT_PLAN,
                        plan.persistedId(),
                        plan.ownerUserId(),
                        plan.deptId()),
                requiredPermission);
    }

    void checkReceiptReadable(ReceiptView receipt, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_RECEIPT,
                        receipt.id(),
                        receipt.ownerUserId(),
                        receipt.deptId()),
                requiredPermission);
    }

    void checkReceiptWritable(Receipt receipt, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_RECEIPT,
                        receipt.persistedId(),
                        receipt.ownerUserId(),
                        receipt.deptId()),
                requiredPermission);
    }
}
