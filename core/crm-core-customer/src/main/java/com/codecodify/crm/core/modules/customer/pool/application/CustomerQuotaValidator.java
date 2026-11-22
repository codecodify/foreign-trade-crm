package com.codecodify.crm.core.modules.customer.pool.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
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
import java.util.Optional;

/**
 * 客户公海流转与私海额度校验器（包内可见）：
 * 集中封装负责人与所属部门启用校验、私海持有上限、锁定上限、自然月领取上限及原负责人冷却期校验。
 */
@Component
@RequiredArgsConstructor
class CustomerQuotaValidator {

    private final CustomerPoolConfigRepository poolConfigRepository;
    private final CustomerRepository customerRepository;
    private final CustomerClaimLogPort claimLogPort;
    private final CurrentUserAccessor currentUserAccessor;
    private final UserApi userApi;
    private final DeptApi deptApi;
    private final Optional<OnlineStatusApi> onlineStatusApi;
    private final Clock clock;

    /** 解析当前已认证且非待改密状态的登录员工及其当前启用部门。 */
    OwnerAssignment resolveAuthenticatedOperator() {
        LoginUser loginUser = currentUserAccessor.getCurrentUser()
                .filter(u -> !u.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份或账号处于待改密状态"));
        return resolveActiveOwner(loginUser.id());
    }

    /** 校验指定员工存在、处于启用状态，且其所属部门（若有）存在并启用。 */
    OwnerAssignment resolveActiveOwner(long userId) {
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

    /** 只读读取当前公海与额度策略。 */
    CustomerPoolPolicy getPolicy() {
        return poolConfigRepository.getPolicy();
    }

    /** 加行锁读取当前公海与额度策略。 */
    CustomerPoolPolicy lockPolicy() {
        return poolConfigRepository.lockPolicy();
    }

    /** 校验目标负责人的私海持有额度是否允许新增 additionalCount 个客户。 */
    void validateOwnerQuotaWithPolicy(CustomerPoolPolicy policy, long ownerUserId, int additionalCount) {
        long currentOwned = customerRepository.countActivePrivateByOwner(ownerUserId, policy.dealCountInLimit());
        policy.assertOwnerQuotaAvailable(currentOwned, additionalCount);
    }

    /**
     * 校验公海主动领取资格（含公海状态、未成交、原负责人冷却期、私海持有上限与当月领取上限），
     * 返回按系统作息时区计算的当前自然月（yyyyMM）。
     */
    int validateClaimWithPolicy(CustomerPoolPolicy policy, Customer customer, long claimerUserId, Instant now) {
        if (customer.ownerUserId() != null) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_ALREADY_CLAIMED);
        }
        if (customer.dealStatus()) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_DEAL_CANNOT_CLAIM);
        }
        policy.assertNotInCooldown(claimerUserId, customer.preOwnerUserId(), customer.poolEnteredTime(), now);
        validateOwnerQuotaWithPolicy(policy, claimerUserId, 1);

        ZoneId zoneId = resolveWorkZone(claimerUserId, now);
        int yearMonth = CustomerPoolPolicy.computeYearMonth(now, zoneId);
        long monthClaims = claimLogPort.countMonthlyClaims(claimerUserId, yearMonth);
        policy.assertMonthlyClaimQuotaAvailable(monthClaims);
        return yearMonth;
    }

    /**
     * 校验主管分配公海客户资格：校验客户仍在公海且目标员工未超私海持有上限
     * （主管分配不受原负责人冷却期与月领取上限限制）。
     */
    void validateAssignWithPolicy(CustomerPoolPolicy policy, Customer customer, long targetOwnerUserId) {
        if (customer.ownerUserId() != null) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_IN_POOL);
        }
        validateOwnerQuotaWithPolicy(policy, targetOwnerUserId, 1);
    }

    /** 校验负责人名下已锁定客户数是否未达个人锁定上限。 */
    void validateLockQuotaWithPolicy(CustomerPoolPolicy policy, long ownerUserId) {
        long currentLocked = customerRepository.countActiveLockedByOwner(ownerUserId);
        policy.assertLockQuotaAvailable(currentLocked);
    }

    private ZoneId resolveWorkZone(long userId, Instant now) {
        return onlineStatusApi
                .map(api -> api.getWorkTimeRange(userId, LocalDate.ofInstant(now, clock.getZone())).zoneId())
                .orElseGet(clock::getZone);
    }

    record OwnerAssignment(long ownerUserId, Long deptId) {
    }
}
