package com.codecodify.crm.core.modules.activity.followup.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpTarget;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * 跟进记录目标校验与操作权限守卫（包内可见）：
 * 封装挂载业务对象（客户/联系人）是否存在、私海状态、读写权限及作者/上级主管删改权限校验。
 */
@Component
@RequiredArgsConstructor
class FollowUpTargetAuthorizer {

    private static final String BIZ_TYPE_CUSTOMER = "customer";
    private static final String BIZ_TYPE_FOLLOW_UP_OWNER_SCOPE = "follow_up_owner_scope";
    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    private static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";
    private static final String PERM_POOL_QUERY = "customer:pool:query";

    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final DataPermissionApi dataPermissionApi;
    private final PermissionChecker permissionChecker;
    private final CurrentUserAccessor currentUserAccessor;

    /** 解析当前已认证且非待改密状态的登录员工及其当前部门 ID。 */
    OperatorContext resolveCurrentOperator() {
        LoginUser user = currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份或账号处于待改密状态"));
        return new OperatorContext(user.id(), user.deptId());
    }

    /**
     * 新增跟进时使用：先在当前写事务内对客户行加排他锁，再做与 {@link #validateTargetWritable} 相同的校验，
     * 避免客户刚被删除又写入一条指向它的跟进记录。
     *
     * @return 目标客户名称（无关联客户时返回 null）
     */
    String lockAndValidateTargetWritable(FollowUpTarget target) {
        return validateTarget(target, customerId -> customerApi.lockCustomer(customerId));
    }

    /**
     * 修改跟进时使用：跟进所属客户不可改动，且跟进还在时客户本就删不掉，这里只做普通读取。
     *
     * @return 目标客户名称（无关联客户时返回 null）
     */
    String validateTargetWritable(FollowUpTarget target) {
        return validateTarget(target, customerId -> customerApi.getCustomer(customerId));
    }

    private String validateTarget(FollowUpTarget target, Function<Long, Optional<CustomerDto>> customerLookup) {
        Long customerId = target.customerId();
        if (customerId == null) {
            return null;
        }
        CustomerDto customer = customerLookup.apply(customerId)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_BIZ_TARGET_NOT_FOUND));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_CUSTOMER_IN_POOL_READ_ONLY);
        }
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_CUSTOMER,
                        customer.id(),
                        customer.ownerUserId(),
                        customer.deptId()),
                PERM_CUSTOMER_UPDATE);
        if (target.contactId() != null) {
            contactApi.validateContactBelongsToCustomer(target.contactId(), customerId);
        }
        return customer.name();
    }

    /** 校验更新跟进时新指定的联系人是否归属该跟进记录的客户。 */
    void validateContactBelongsToTargetCustomer(Long customerId, Long contactId) {
        if (contactId != null && customerId != null) {
            contactApi.validateContactBelongsToCustomer(contactId, customerId);
        }
    }

    /**
     * 校验当前用户对给定客户的跟进记录是否具备读取权限：
     * 私海客户走 DataPermissionApi 行级读权限校验；公海客户要求具备客户查询或公海查询权限。
     */
    void checkCustomerFollowUpReadable(Long customerId) {
        if (customerId == null) {
            return;
        }
        CustomerDto customer = customerApi.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_BIZ_TARGET_NOT_FOUND));
        if (customer.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_CUSTOMER,
                            customer.id(),
                            customer.ownerUserId(),
                            customer.deptId()),
                    PERM_CUSTOMER_QUERY);
            return;
        }
        if (!permissionChecker.hasPermission(PERM_CUSTOMER_QUERY)
                && !permissionChecker.hasPermission(PERM_POOL_QUERY)) {
            throw new AccessDeniedException("缺少公海或客户查看权限");
        }
    }

    /**
     * 校验当前登录用户是否为该跟进记录的创建人本人（ownerUserId）或覆盖该记录部门的上级主管/老板；
     * 其他普通协作成员禁止修改或删除他人撰写的跟进记录。
     */
    void assertAuthorOrSupervisor(FollowUp followUp, String requiredPermission) {
        OperatorContext current = resolveCurrentOperator();
        if (Objects.equals(followUp.ownerUserId(), current.userId())) {
            return;
        }
        try {
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_FOLLOW_UP_OWNER_SCOPE,
                            followUp.persistedId(),
                            followUp.ownerUserId(),
                            followUp.deptId()),
                    requiredPermission);
        } catch (AccessDeniedException _) {
            throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_MODIFY_FORBIDDEN);
        }
    }

    record OperatorContext(long userId, Long deptId) {
    }
}
