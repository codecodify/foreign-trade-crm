package com.codecodify.crm.core.modules.activity.task.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;
import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.dept.DeptApi;
import com.codecodify.crm.core.modules.system.api.dept.DeptDto;
import com.codecodify.crm.core.modules.system.api.user.OnlineStatusApi;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * 待办任务执行人资格校验与读写权限守卫（包内可见）。
 */
@Component
@RequiredArgsConstructor
class TaskAccessAuthorizer {

    static final String BIZ_TYPE_TASK = "activity_task";
    private static final String BIZ_TYPE_TASK_OWNER_SCOPE = "activity_task_owner_scope";
    private static final String BIZ_TYPE_CUSTOMER = "customer";
    private static final String PERM_TASK_QUERY = "activity:task:query";
    private static final String PERM_CUSTOMER_UPDATE = "customer:customer:update";

    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final DataPermissionApi dataPermissionApi;
    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final Optional<OnlineStatusApi> onlineStatusApi;
    private final Clock clock;

    /** 获取当前已认证登录员工 ID（无登录上下文时返回 null）。 */
    Long currentUserIdOrNull() {
        return currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .map(LoginUser::id)
                .orElse(null);
    }

    /** 解析并校验目标执行人存在且启用，同时校验其所属部门（若有）存在且启用。 */
    AssigneeAssignment resolveAndValidateAssignee(Long requestedAssigneeId) {
        long assigneeId;
        if (requestedAssigneeId != null) {
            assigneeId = requestedAssigneeId;
        } else {
            LoginUser user = currentUserAccessor.getCurrentUser()
                    .filter(u -> !u.passwordChangeRequired())
                    .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
            assigneeId = user.id();
        }
        UserDto user = userApi.getUser(assigneeId)
                .filter(u -> u.status() == 0)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_ASSIGNEE_INVALID));
        Long deptId = user.deptId();
        if (deptId != null) {
            DeptDto dept = deptApi.getDept(deptId)
                    .filter(d -> d.status() == 0)
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_ASSIGNEE_INVALID));
            deptId = dept.id();
        }
        return new AssigneeAssignment(user.id(), deptId);
    }

    /** 校验任务关联的客户（及可选联系人）存在且处于私海，并校验当前用户具备该客户的写权限。 */
    void validateCustomerAndContactIfPresent(Long customerId, Long contactId) {
        validateCustomerAndContact(customerId, contactId, id -> customerApi.getCustomer(id));
    }

    /**
     * 新建任务时使用：先在当前写事务内对客户行加排他锁，再做与 {@link #validateCustomerAndContactIfPresent}
     * 相同的校验，避免客户刚被删除又写入一条指向它的任务。
     */
    void lockAndValidateCustomerAndContactIfPresent(Long customerId, Long contactId) {
        validateCustomerAndContact(customerId, contactId, id -> customerApi.lockCustomer(id));
    }

    private void validateCustomerAndContact(Long customerId, Long contactId,
                                            Function<Long, Optional<CustomerDto>> customerLookup) {
        if (customerId == null) {
            if (contactId != null) {
                throw new com.codecodify.crm.core.common.error.InvalidParameterException("指定联系人时必须同时指定关联客户");
            }
            return;
        }
        CustomerDto customer = customerLookup.apply(customerId)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_BIZ_TARGET_NOT_FOUND));
        if (customer.ownerUserId() == null) {
            throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_CUSTOMER_IN_POOL_READ_ONLY);
        }
        dataPermissionApi.checkWritePermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_CUSTOMER, customer.id(), customer.ownerUserId(), customer.deptId()),
                PERM_CUSTOMER_UPDATE);
        if (contactId != null) {
            contactApi.validateContactBelongsToCustomer(contactId, customerId);
        }
    }

    /** 校验当前登录用户对指定待办任务具备读权限。 */
    void checkTaskReadable(ActivityTaskView task) {
        dataPermissionApi.checkReadPermission(
                new ResourcePermissionContext(
                        BIZ_TYPE_TASK, task.id(), task.assigneeUserId(), task.deptId()),
                PERM_TASK_QUERY);
    }

    /** 校验当前登录用户是否为该待办任务的执行人本人或覆盖该部门的上级主管/老板。 */
    void assertAssigneeOrSupervisor(ActivityTask task, String requiredPermission) {
        Long currentUserId = currentUserIdOrNull();
        if (currentUserId != null && Objects.equals(task.assigneeUserId(), currentUserId)) {
            return;
        }
        try {
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_TASK_OWNER_SCOPE,
                            task.persistedId(),
                            task.assigneeUserId(),
                            task.deptId()),
                    requiredPermission);
        } catch (AccessDeniedException _) {
            throw new BusinessException(ActivityErrorCodes.TASK_OWNER_ONLY_OPERATION);
        }
    }

    /** 计算系统全局作息时区下“今日”的 UTC 起止区间 [todayStart, tomorrowStart)。 */
    TodayWindow resolveTodayWindow(Instant now) {
        Long userId = currentUserIdOrNull();
        ZoneId zoneId = (userId != null ? onlineStatusApi : Optional.<OnlineStatusApi>empty())
                .map(api -> api.getWorkTimeRange(userId, LocalDate.ofInstant(now, clock.getZone())).zoneId())
                .orElseGet(clock::getZone);
        LocalDate today = now.atZone(zoneId).toLocalDate();
        Instant todayStart = today.atStartOfDay(zoneId).toInstant();
        Instant tomorrowStart = today.plusDays(1).atStartOfDay(zoneId).toInstant();
        return new TodayWindow(todayStart, tomorrowStart);
    }

    record AssigneeAssignment(long assigneeUserId, Long deptId) {
    }

    record TodayWindow(Instant todayStart, Instant tomorrowStart) {
    }
}
