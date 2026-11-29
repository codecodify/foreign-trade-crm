package com.codecodify.crm.core.modules.order.contract.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.order.OrderErrorCodes;
import com.codecodify.crm.core.modules.order.contract.application.dto.OrderView;
import com.codecodify.crm.core.modules.order.contract.domain.model.Order;
import com.codecodify.crm.core.modules.order.contract.domain.model.OrderOwnership;
import com.codecodify.crm.core.modules.quotation.api.QuotationApi;
import com.codecodify.crm.core.modules.quotation.api.dto.QuotationDto;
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

import java.util.Set;

/**
 * 销售订单模块权限、归属负责人、业绩归属人与关联客户/商机/报价单/联系人校验守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class OrderAccessAuthorizer {

    static final String BIZ_TYPE_ORDER = "order";
    static final int ENABLED_STATUS = 0;

    /** 允许关联或转化为销售订单的报价单状态码集合：2-已批准、4-已发送、5-客户已确认、6-已转PI。 */
    private static final Set<Integer> CONVERTIBLE_QUOTATION_STATUSES = Set.of(2, 4, 5, 6);

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final OpportunityApi opportunityApi;
    private final QuotationApi quotationApi;
    private final DataPermissionApi dataPermissionApi;

    record UserDeptAssignment(long userId, Long deptId) {
    }

    long currentOperatorUserId() {
        return currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .map(LoginUser::id)
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    UserDeptAssignment resolveAndValidateOwner(Long requestedOwnerUserId) {
        if (requestedOwnerUserId != null) {
            return validateActiveUser(requestedOwnerUserId);
        }
        return validateActiveUser(currentOperatorUserId());
    }

    UserDeptAssignment validateActiveUser(long userId) {
        UserDto user = userApi.getUser(userId)
                .filter(u -> u.status() == ENABLED_STATUS && u.deptId() != null)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_OWNER_INVALID));
        DeptDto dept = deptApi.getDept(user.deptId())
                .filter(d -> d.status() == ENABLED_STATUS)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_OWNER_INVALID));
        return new UserDeptAssignment(user.id(), dept.id());
    }

    OrderOwnership resolveOrderOwnership(Long requestedOwnerUserId, Long requestedPerfOwnerUserId) {
        UserDeptAssignment owner = resolveAndValidateOwner(requestedOwnerUserId);
        if (requestedPerfOwnerUserId == null || requestedPerfOwnerUserId == owner.userId()) {
            return OrderOwnership.of(owner.userId(), owner.deptId(), owner.userId(), owner.deptId());
        }
        UserDeptAssignment perfOwner = validateActiveUser(requestedPerfOwnerUserId);
        return OrderOwnership.of(owner.userId(), owner.deptId(), perfOwner.userId(), perfOwner.deptId());
    }

    /** 在当前写事务内对客户行加排他锁，并校验客户存在且处于私海（先锁客户行、再写销售订单）。 */
    CustomerDto lockPrivateCustomer(long customerId) {
        CustomerDto customer = customerApi.lockCustomer(customerId)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_CUSTOMER_IN_POOL));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(OrderErrorCodes.ORDER_CUSTOMER_IN_POOL);
        }
        return customer;
    }

    /** 修改订单时校验所属客户仍在私海（不加客户行锁，避免与客户删除/合并互相等锁）。 */
    void validatePrivateCustomer(long customerId) {
        CustomerDto customer = customerApi.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_CUSTOMER_IN_POOL));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(OrderErrorCodes.ORDER_CUSTOMER_IN_POOL);
        }
    }

    /** 指定了商机时加锁校验其归属指定客户（加锁顺序：客户在前、商机次之）。 */
    void lockAndValidateOpportunityIfPresent(long customerId, Long opportunityId) {
        if (opportunityId != null) {
            opportunityApi.validateOpportunityBelongsToCustomer(opportunityId, customerId);
        }
    }

    /**
     * 指定了报价单时加锁校验该报价单存在、归属同一客户且处于已批准/已发送/已确认/已转 PI 状态
     * （加锁顺序：客户 → 商机 → 报价单 → 产品）。
     */
    QuotationDto lockAndValidateQuotationIfPresent(long customerId, Long quotationId) {
        if (quotationId == null) {
            return null;
        }
        QuotationDto quotation = quotationApi.lockQuotation(quotationId)
                .orElseThrow(() -> new BusinessException(OrderErrorCodes.ORDER_QUOTATION_NOT_CONVERTIBLE));
        if (quotation.customerId() != customerId) {
            throw new BusinessException(OrderErrorCodes.ORDER_QUOTATION_CUSTOMER_MISMATCH);
        }
        if (!CONVERTIBLE_QUOTATION_STATUSES.contains(quotation.status())) {
            throw new BusinessException(OrderErrorCodes.ORDER_QUOTATION_NOT_CONVERTIBLE);
        }
        return quotation;
    }

    /** 指定了 contactId 时校验该联系人归属指定客户。 */
    void validateContactIfPresent(long customerId, Long contactId) {
        if (contactId != null) {
            contactApi.validateContactBelongsToCustomer(contactId, customerId);
        }
    }

    void checkReadable(OrderView order, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_ORDER,
                        order.id(),
                        order.ownerUserId(),
                        order.deptId()),
                requiredPermission);
    }

    void checkWritable(Order order, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_ORDER,
                        order.persistedId(),
                        order.ownerUserId(),
                        order.deptId()),
                requiredPermission);
    }
}
