package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 客户访问权限与负责人资格守卫（包内可见）：
 * 统一封装私海/公海读权限判断、私海写锁获取与写权限校验、以及目标负责人与所属部门启用状态校验，
 * 供客户应用服务与联系人应用服务共享，避免应用服务之间互相耦合。
 */
@Component
@RequiredArgsConstructor
final class CustomerAccessAuthorizer {

    static final String BIZ_TYPE_CUSTOMER = "customer";
    private static final String BIZ_TYPE_OWNER_SCOPE = "customer_owner_scope";
    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    private static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";
    private static final String PERM_CUSTOMER_DELETE = "customer:customer:delete";
    private static final String PERM_POOL_QUERY = "customer:pool:query";

    private final CustomerRepository customerRepository;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final PermissionChecker permissionChecker;
    private final DataPermissionApi dataPermissionApi;
    private final CustomerAuditOperatorResolver operatorResolver;

    /** 加行锁读取未删除客户，不存在时抛出 CUSTOMER_NOT_FOUND。 */
    Customer lockCustomerOrThrow(long customerId) {
        return customerRepository.lockById(customerId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
    }

    /** 加行锁读取客户，校验其处于私海且当前用户具备写权限。 */
    Customer lockWritablePrivateCustomer(long customerId) {
        Customer customer = lockCustomerOrThrow(customerId);
        customer.assertInPrivatePool();
        dataPermissionApi.checkWritePermission(toPermissionContext(customer), PERM_CUSTOMER_UPDATE);
        return customer;
    }

    /** 加行锁读取客户，校验其处于私海且当前用户是负责人或上级主管（禁止普通读写协作成员删除客户）。 */
    Customer lockDeletableByOwnerOrSupervisor(long customerId) {
        Customer customer = lockCustomerOrThrow(customerId);
        customer.assertInPrivatePool();
        ResourcePermissionContext ctx = toPermissionContext(customer);
        dataPermissionApi.checkWritePermission(ctx, PERM_CUSTOMER_DELETE);
        Integer myLevel = dataPermissionApi.getMyPermissionLevel(ctx);
        if (myLevel != null && myLevel > 0) {
            try {
                dataPermissionApi.checkWritePermission(
                        new ResourcePermissionContext(
                                BIZ_TYPE_OWNER_SCOPE, customer.persistedId(), customer.ownerUserId(), customer.deptId()),
                        PERM_CUSTOMER_DELETE);
            } catch (AccessDeniedException _) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION);
            }
        }
        return customer;
    }

    /**
     * 校验当前用户对给定客户的读权限，并返回权限级别（0 负责人 / 10 读写成员 / 20 只读成员 / null）：
     * 私海客户走 DataPermissionApi 行级读权限校验；公海客户要求具备客户查询或公海查询功能权限。
     */
    Integer checkReadPermissionAndResolveLevel(CustomerView customer) {
        if (customer.ownerUserId() != null) {
            ResourcePermissionContext ctx = new ResourcePermissionContext(
                    BIZ_TYPE_CUSTOMER, customer.id(), customer.ownerUserId(), customer.deptId());
            dataPermissionApi.checkReadPermission(ctx, PERM_CUSTOMER_QUERY);
            return dataPermissionApi.getMyPermissionLevel(ctx);
        }
        if (!permissionChecker.hasPermission(PERM_CUSTOMER_QUERY)
                && !permissionChecker.hasPermission(PERM_POOL_QUERY)) {
            throw new AccessDeniedException("缺少公海或客户查看权限");
        }
        return null;
    }

    /** 解析并校验目标负责人及其所属部门均处于启用状态。 */
    OwnerAssignment resolveAndValidateOwner(Long requestedOwnerId) {
        long ownerUserId = requestedOwnerId != null ? requestedOwnerId : operatorResolver.resolve();
        if (ownerUserId <= 0) {
            throw new InvalidParameterException("未指定负责人且当前无登录用户上下文");
        }
        UserDto owner = userApi.getUser(ownerUserId)
                .filter(user -> user.status() == 0)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
        Long deptId = owner.deptId();
        if (deptId != null) {
            DeptDto dept = deptApi.getDept(deptId)
                    .filter(d -> d.status() == 0)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
            deptId = dept.id();
        }
        return new OwnerAssignment(ownerUserId, deptId);
    }

    private static ResourcePermissionContext toPermissionContext(Customer customer) {
        return new ResourcePermissionContext(
                BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId());
    }

    /** 已通过启用状态校验的负责人及当时所属部门。 */
    record OwnerAssignment(long ownerUserId, Long deptId) {
    }
}
