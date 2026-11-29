package com.codecodify.crm.core.modules.opportunity.pipeline.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.opportunity.OpportunityErrorCodes;
import com.codecodify.crm.core.modules.opportunity.pipeline.application.dto.OpportunityView;
import com.codecodify.crm.core.modules.opportunity.pipeline.domain.model.Opportunity;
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
 * 商机关联私海客户/联系人一致性校验与行级读写权限守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class OpportunityAccessAuthorizer {

    static final String BIZ_TYPE_OPPORTUNITY = "opportunity";
    static final int ENABLED_STATUS = 0;

    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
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
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_OWNER_INVALID));
        DeptDto dept = deptApi.getDept(user.deptId())
                .filter(d -> d.status() == ENABLED_STATUS)
                .orElseThrow(() -> new BusinessException(OpportunityErrorCodes.OPPORTUNITY_OWNER_INVALID));
        return new OwnerAssignment(user.id(), dept.id());
    }

    /**
     * 在当前写事务内对客户行加排他锁，并校验客户存在且处于私海（先锁客户行、再写商机及其明细）。
     * 客户不存在、已删除或在公海时都按“不可挂商机”处理。
     */
    CustomerDto lockPrivateCustomer(long customerId) {
        CustomerDto customer = customerApi.lockCustomer(customerId)
                .orElseThrow(() -> new BusinessException(
                        OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE);
        }
        return customer;
    }

    /**
     * 修改商机时校验所属客户仍在私海。商机的所属客户不可改动，且商机还在时客户本就删不掉，
     * 所以这里只做普通读取，不加客户行锁（否则会与“先锁客户行、再处理其名下商机”的删除、合并互相等锁）。
     */
    void validatePrivateCustomer(long customerId) {
        CustomerDto customer = customerApi.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(
                        OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(OpportunityErrorCodes.OPPORTUNITY_CUSTOMER_IN_POOL_CANNOT_CREATE);
        }
    }

    /** 指定了 contactId 时校验该联系人归属指定客户。 */
    void validateContactIfPresent(long customerId, Long contactId) {
        if (contactId != null) {
            contactApi.validateContactBelongsToCustomer(contactId, customerId);
        }
    }

    void checkReadable(OpportunityView opportunity, String requiredPermission) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_OPPORTUNITY,
                        opportunity.id(),
                        opportunity.ownerUserId(),
                        opportunity.deptId()),
                requiredPermission);
    }

    void checkWritable(Opportunity opportunity, String requiredPermission) {
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_OPPORTUNITY,
                        opportunity.persistedId(),
                        opportunity.ownerUserId(),
                        opportunity.deptId()),
                requiredPermission);
    }
}
