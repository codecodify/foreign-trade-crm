package com.codecodify.crm.core.modules.customer.transfer.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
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
 * 客户所有权级操作权限与接收人额度校验器（包内可见）：
 * 供团队协作、客户转移与客户合并三个应用服务共享，避免应用服务之间直接相互依赖。
 */
@Component
@RequiredArgsConstructor
class CustomerOwnershipAuthorizer {

    static final String BIZ_TYPE_CUSTOMER = "customer";
    private static final String BIZ_TYPE_OWNER_SCOPE = "customer_owner_scope";

    private final CustomerPoolConfigRepository poolConfigRepository;
    private final CustomerRepository customerRepository;
    private final DataPermissionApi dataPermissionApi;
    private final UserApi userApi;
    private final DeptApi deptApi;

    /**
     * 校验客户处于私海，且当前登录用户是该客户负责人或覆盖该客户部门的上级主管/老板；
     * 若当前用户仅是读写协作成员（permission_level = 10），抛出 CUSTOMER_OWNER_ONLY_OPERATION。
     */
    void assertOwnerOrSupervisorScope(Customer customer, String permission) {
        customer.assertInPrivatePool();
        ResourcePermissionContext ctx = new ResourcePermissionContext(
                BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId());
        dataPermissionApi.checkWritePermission(ctx, permission);
        Integer myLevel = dataPermissionApi.getMyPermissionLevel(ctx);
        if (myLevel != null && myLevel > 0) {
            try {
                dataPermissionApi.checkWritePermission(
                        new ResourcePermissionContext(
                                BIZ_TYPE_OWNER_SCOPE,
                                customer.persistedId(),
                                customer.ownerUserId(),
                                customer.deptId()),
                        permission);
            } catch (AccessDeniedException _) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION);
            }
        }
    }

    /** 校验目标接收人（或协作成员）存在且处于启用状态；若需作为负责人接收客户，同时校验其所属部门（若有）启用。 */
    OwnerAssignment resolveActiveTargetOwner(long userId) {
        UserDto user = userApi.getUser(userId)
                .filter(u -> u.status() == 0)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
        Long deptId = user.deptId();
        if (deptId != null) {
            DeptDto dept = deptApi.getDept(deptId)
                    .filter(d -> d.status() == 0)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
            deptId = dept.id();
        }
        return new OwnerAssignment(user.id(), deptId);
    }

    /** 校验目标协作成员用户存在且处于启用状态。 */
    void validateActiveMemberUser(long userId) {
        userApi.getUser(userId)
                .filter(u -> u.status() == 0)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_TARGET_OWNER_INVALID));
    }

    /** 加行锁读取当前公海与私海额度配置策略。 */
    CustomerPoolPolicy lockPolicy() {
        return poolConfigRepository.lockPolicy();
    }

    /** 校验接收人在新增 additionalCount 个私海客户后是否超过私海持有上限。 */
    void validateOwnerQuotaWithPolicy(CustomerPoolPolicy policy, long targetOwnerUserId, int additionalCount) {
        if (additionalCount <= 0) {
            return;
        }
        long currentOwned = customerRepository.countActivePrivateByOwner(
                targetOwnerUserId, policy.dealCountInLimit());
        policy.assertOwnerQuotaAvailable(currentOwned, additionalCount);
    }

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }
}
