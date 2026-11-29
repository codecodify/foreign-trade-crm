package com.codecodify.crm.core.modules.quotation.quote.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.api.OpportunityApi;
import com.codecodify.crm.core.modules.quotation.QuotationErrorCodes;
import com.codecodify.crm.core.modules.quotation.quote.application.dto.QuotationView;
import com.codecodify.crm.core.modules.quotation.quote.domain.model.Quotation;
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
 * 报价单关联客户/商机/联系人一致性校验与行级读写权限守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class QuotationAccessAuthorizer {

    static final String BIZ_TYPE_QUOTATION = "quotation";
    static final int ENABLED_STATUS = 0;

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final OpportunityApi opportunityApi;
    private final DataPermissionApi dataPermissionApi;

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }

    OwnerAssignment resolveAndValidateOwner(Long requestedOwnerUserId) {
        if (requestedOwnerUserId != null) {
            return validateActiveOwner(requestedOwnerUserId);
        }
        LoginUser current = currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
        return validateActiveOwner(current.id());
    }

    OwnerAssignment validateActiveOwner(long ownerUserId) {
        UserDto user = userApi.getUser(ownerUserId)
                .filter(u -> u.status() == ENABLED_STATUS && u.deptId() != null)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_OWNER_INVALID));
        DeptDto dept = deptApi.getDept(user.deptId())
                .filter(d -> d.status() == ENABLED_STATUS)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_OWNER_INVALID));
        return new OwnerAssignment(user.id(), dept.id());
    }

    /** 校验关联客户存在且处于私海，并在指定了 opportunityId 或 contactId 时校验均归属同一客户。 */
    CustomerDto validatePrivateCustomerAndRelations(
            long customerId,
            Long opportunityId,
            Long contactId) {
        CustomerDto customer = customerApi.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(QuotationErrorCodes.QUOTATION_CUSTOMER_IN_POOL));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(QuotationErrorCodes.QUOTATION_CUSTOMER_IN_POOL);
        }
        if (opportunityId != null) {
            opportunityApi.validateOpportunityBelongsToCustomer(opportunityId, customerId);
        }
        if (contactId != null) {
            contactApi.validateContactBelongsToCustomer(contactId, customerId);
        }
        return customer;
    }

    void checkReadable(QuotationView quotation, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_QUOTATION,
                        quotation.id(),
                        quotation.ownerUserId(),
                        quotation.deptId()),
                requiredPermission);
    }

    void checkWritable(Quotation quotation, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_QUOTATION,
                        quotation.persistedId(),
                        quotation.ownerUserId(),
                        quotation.deptId()),
                requiredPermission);
    }
}
