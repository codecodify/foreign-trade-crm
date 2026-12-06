package com.codecodify.crm.core.modules.customer.pool.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolAssignCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolClaimCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolPutBackCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolTurnoverView;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerClaimLogPort;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerOwnerRecordPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.model.OwnerActionType;
import com.codecodify.crm.core.modules.customer.profile.application.dto.ContactView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageQuery;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerPageView;
import com.codecodify.crm.core.modules.customer.profile.application.dto.CustomerView;
import com.codecodify.crm.core.modules.customer.profile.application.port.ContactQueryPort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerPoolLifecyclePort;
import com.codecodify.crm.core.modules.customer.profile.application.port.CustomerQueryPort;
import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;
import com.codecodify.crm.core.modules.customer.profile.domain.repository.CustomerRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import com.codecodify.crm.core.modules.system.api.datapermission.BizMemberDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataScopeDto;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 客户公海与私海流转应用服务：
 * 负责公海客户查询、公海抢单领取、主管分配、手动退回公海、私海锁定/解锁、即将进公海预警、
 * 超期自动回收以及负责人变更流水记录。
 */
@Service
@RequiredArgsConstructor
public class CustomerPoolService implements CustomerPoolLifecyclePort {

    private static final String BIZ_TYPE_CUSTOMER = "customer";
    private static final String PERM_CUSTOMER_QUERY = "customer:customer:query";
    private static final String PERM_POOL_PUT_BACK = "customer:pool:put-back";
    private static final String PERM_CUSTOMER_LOCK = "customer:customer:lock";
    private static final String AUTO_RECYCLE_REASON = "超时自动回收";

    private final CustomerRepository customerRepository;
    private final CustomerQueryPort customerQueries;
    private final ContactQueryPort contactQueries;
    private final CustomerOwnerRecordPort ownerRecordPort;
    private final CustomerClaimLogPort claimLogPort;
    private final CustomerQuotaValidator quotaValidator;
    private final DataPermissionApi dataPermissionApi;
    private final UserApi userApi;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    @Override
    public void validateOwnerQuotaBeforeCreate(long ownerUserId) {
        CustomerPoolPolicy policy = quotaValidator.lockPolicy();
        quotaValidator.validateOwnerQuotaWithPolicy(policy, ownerUserId, 1);
    }

    @Override
    public void recordCustomerCreated(long customerId, long ownerUserId, long operatorUserId, Instant now) {
        ownerRecordPort.appendRecord(
                customerId,
                OwnerActionType.CREATE.code(),
                null,
                ownerUserId,
                operatorUserId,
                "客户建档",
                now);
    }

    /**
     * 供看板统计：公海周转。归属流水表没有标准的负责人列，数据权限拦截器管不到，
     * 所以这里先解析当前用户在客户查询权限下的数据范围，再按流水的变更前负责人（回收）或领取人（领取）过滤：
     * 全公司范围不过滤；其余范围只统计本人以及数据范围内各部门员工（含已停用员工）的流水。
     * 当前用户不具备客户查询权限时抛出访问拒绝。
     */
    public PoolTurnoverView getPoolStatisticsRaw(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        DataScopeDto scope = dataPermissionApi.resolveDataScope(PERM_CUSTOMER_QUERY);
        if (!scope.permitted()) {
            throw new AccessDeniedException("缺少数据访问功能权限：" + PERM_CUSTOMER_QUERY);
        }
        Set<Long> visibleUserIds = scope.allAccess() ? null : resolveVisibleUserIds(scope);

        long autoRecycledCount = ownerRecordPort.countByFromUser(
                List.of(OwnerActionType.AUTO_RECYCLE.code()), startTime, endTime, visibleUserIds);
        long putBackCount = ownerRecordPort.countByFromUser(
                List.of(OwnerActionType.PUT_BACK.code()), startTime, endTime, visibleUserIds);
        long claimedCount = ownerRecordPort.countByToUser(
                List.of(OwnerActionType.CLAIM.code()), startTime, endTime, visibleUserIds);
        long claimedThenDealtCount = ownerRecordPort.countClaimedThenDealt(startTime, endTime, visibleUserIds);
        return new PoolTurnoverView(
                autoRecycledCount + putBackCount, autoRecycledCount, putBackCount,
                claimedCount, claimedThenDealtCount);
    }

    private Set<Long> resolveVisibleUserIds(DataScopeDto scope) {
        Set<Long> userIds = new HashSet<>();
        userIds.add(scope.currentUserId());
        if (!scope.deptIds().isEmpty()) {
            for (UserDto user : userApi.getUsersByDeptIds(scope.deptIds())) {
                userIds.add(user.id());
            }
        }
        return userIds;
    }

    /** 分页查询公海客户列表（仅 owner_user_id IS NULL）。 */
    public CustomerPageView getPoolCustomerPage(CustomerPageQuery query) {
        CustomerPageQuery effective = query == null ? CustomerPageQuery.defaultQuery() : query;
        CustomerPageView page = customerQueries.getPoolCustomerPage(effective);
        if (page.items().isEmpty()) {
            return page;
        }
        return new CustomerPageView(page.total(), enrichPrimaryContacts(page.items()));
    }

    /** 查询公海客户档案视图（校验该客户当前确实处于公海）。 */
    public CustomerView getPoolCustomer(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("客户 ID 必须为正整数");
        }
        CustomerView customer = customerQueries.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        if (customer.ownerUserId() != null) {
            throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_IN_POOL);
        }
        ContactView primary = contactQueries.findPrimaryByCustomerId(customerId).orElse(null);
        return customer.withPrimaryContactAndPermission(primary, null);
    }

    /** 查询公海客户名下的联系人列表。 */
    public List<ContactView> listPoolCustomerContacts(long customerId) {
        getPoolCustomer(customerId);
        return contactQueries.listByCustomerId(customerId);
    }

    /** 查询公海客户的归属变更历史流水。 */
    public List<OwnerRecordView> listPoolCustomerOwnerRecords(long customerId) {
        getPoolCustomer(customerId);
        return enrichOwnerRecordUserNames(ownerRecordPort.listByCustomerId(customerId));
    }

    /** 查询指定客户的归属变更历史流水（私海客户需校验当前用户读权限）。 */
    public List<OwnerRecordView> listOwnerRecords(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        CustomerView customer = customerQueries.getCustomer(customerId)
                .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
        if (customer.ownerUserId() != null) {
            dataPermissionApi.checkReadPermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_CUSTOMER, customer.id(), customer.ownerUserId(), customer.deptId()),
                    PERM_CUSTOMER_QUERY);
        }
        return enrichOwnerRecordUserNames(ownerRecordPort.listByCustomerId(customerId));
    }

    /** 业务员从公海主动领取客户（含行锁、冷却期、持有上限、月领取上限与条件更新防并发抢单）。 */
    public void claimCustomer(PoolClaimCommand command) {
        Objects.requireNonNull(command, "PoolClaimCommand 不能为空");
        var claimer = quotaValidator.resolveAuthenticatedOperator();
        writeTransactions.required(() -> {
            CustomerPoolPolicy policy = quotaValidator.lockPolicy();
            Customer customer = customerRepository.lockById(command.customerId())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            Instant now = clock.instant();
            int yearMonth = quotaValidator.validateClaimWithPolicy(policy, customer, claimer.ownerUserId(), now);

            boolean updated = customerRepository.claimFromPoolConditionally(
                    customer.persistedId(),
                    claimer.ownerUserId(),
                    claimer.deptId(),
                    now,
                    claimer.ownerUserId(),
                    now);
            if (!updated) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_ALREADY_CLAIMED);
            }
            ownerRecordPort.appendRecord(
                    customer.persistedId(),
                    OwnerActionType.CLAIM.code(),
                    null,
                    claimer.ownerUserId(),
                    claimer.ownerUserId(),
                    "公海领取",
                    now);
            claimLogPort.appendClaimLog(customer.persistedId(), claimer.ownerUserId(), yearMonth, now);
        });
    }

    /** 主管/老板将公海客户分配给指定启用员工（校验目标员工私海持有上限，不受冷却期与月领取上限限制）。 */
    public void assignCustomer(PoolAssignCommand command) {
        Objects.requireNonNull(command, "PoolAssignCommand 不能为空");
        var targetOwner = quotaValidator.resolveActiveOwner(command.targetOwnerUserId());
        long operator = operatorResolver.resolve();
        writeTransactions.required(() -> {
            CustomerPoolPolicy policy = quotaValidator.lockPolicy();
            Customer customer = customerRepository.lockById(command.customerId())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            quotaValidator.validateAssignWithPolicy(policy, customer, targetOwner.ownerUserId());

            Instant now = clock.instant();
            boolean updated = customerRepository.claimFromPoolConditionally(
                    customer.persistedId(),
                    targetOwner.ownerUserId(),
                    targetOwner.deptId(),
                    now,
                    operator,
                    now);
            if (!updated) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_ALREADY_CLAIMED);
            }
            String reason = command.reason() != null ? command.reason() : "主管分配";
            ownerRecordPort.appendRecord(
                    customer.persistedId(),
                    OwnerActionType.ASSIGN.code(),
                    null,
                    targetOwner.ownerUserId(),
                    operator,
                    reason,
                    now);
        });
    }

    /** 将私海客户手动退回公海（校验写权限与未锁定状态，退回后清空原私海团队协作成员）。 */
    public void putBackToPool(PoolPutBackCommand command) {
        Objects.requireNonNull(command, "PoolPutBackCommand 不能为空");
        writeTransactions.required(() -> {
            Customer customer = customerRepository.lockById(command.customerId())
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            if (customer.ownership().isInPool()) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_ALREADY_IN_POOL);
            }
            ResourcePermissionContext ctx = new ResourcePermissionContext(
                    BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId());
            dataPermissionApi.checkWritePermission(ctx, PERM_POOL_PUT_BACK);
            Integer myLevel = dataPermissionApi.getMyPermissionLevel(ctx);
            if (myLevel != null && myLevel > 0) {
                try {
                    dataPermissionApi.checkWritePermission(
                            new ResourcePermissionContext(
                                    "customer_owner_scope",
                                    customer.persistedId(),
                                    customer.ownerUserId(),
                                    customer.deptId()),
                            PERM_POOL_PUT_BACK);
                } catch (org.springframework.security.access.AccessDeniedException _) {
                    throw new BusinessException(CustomerErrorCodes.CUSTOMER_OWNER_ONLY_OPERATION);
                }
            }

            Long preOwnerId = customer.ownerUserId();
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            String reason = command.reason() != null ? command.reason() : "手动退回公海";

            customer.putBackToPool(reason, now);
            if (!customerRepository.putBackToPool(customer, operator, now)) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND);
            }
            clearCollaborationMembers(customer.persistedId());
            ownerRecordPort.appendRecord(
                    customer.persistedId(),
                    OwnerActionType.PUT_BACK.code(),
                    preOwnerId,
                    null,
                    operator,
                    reason,
                    now);
        });
    }

    /** 锁定私海客户（已锁定客户禁止手动退回公海并豁免自动回收）。 */
    public void lockCustomer(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        writeTransactions.required(() -> {
            CustomerPoolPolicy policy = quotaValidator.lockPolicy();
            Customer customer = customerRepository.lockById(customerId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            customer.assertInPrivatePool();
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId()),
                    PERM_CUSTOMER_LOCK);

            if (customer.dealStatus()) {
                throw new BusinessException(CustomerErrorCodes.CUSTOMER_DEAL_LOCK_NOT_NEEDED);
            }
            if (!customer.lockStatus()) {
                quotaValidator.validateLockQuotaWithPolicy(policy, customer.ownerUserId());
                customer.lock();
                Instant now = clock.instant();
                long operator = operatorResolver.resolve();
                customerRepository.updateLockStatus(customer, operator, now);
            }
        });
    }

    /** 解锁私海客户。 */
    public void unlockCustomer(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        writeTransactions.required(() -> {
            Customer customer = customerRepository.lockById(customerId)
                    .orElseThrow(() -> new BusinessException(CustomerErrorCodes.CUSTOMER_NOT_FOUND));
            customer.assertInPrivatePool();
            dataPermissionApi.checkWritePermission(
                    new ResourcePermissionContext(
                            BIZ_TYPE_CUSTOMER, customer.persistedId(), customer.ownerUserId(), customer.deptId()),
                    PERM_CUSTOMER_LOCK);

            if (customer.lockStatus()) {
                customer.unlock();
                Instant now = clock.instant();
                long operator = operatorResolver.resolve();
                customerRepository.updateLockStatus(customer, operator, now);
            }
        });
    }

    /** 分页查询即将自动回收进公海的预警私海客户列表（受当前用户数据权限过滤）。 */
    public CustomerPageView getExpiringCustomerPage(CustomerPageQuery query) {
        CustomerPageQuery effective = query == null ? CustomerPageQuery.defaultQuery() : query;
        CustomerPoolPolicy policy = quotaValidator.getPolicy();
        if (!policy.enabled()) {
            return new CustomerPageView(0L, List.of());
        }
        Instant now = clock.instant();
        List<CustomerView> matching = customerQueries.listVisibleUnlockedPrivateCustomers()
                .stream()
                .filter(c -> matchesFilter(c, effective))
                .filter(c -> policy.isExpiringSoon(
                        c.level(), c.dealStatus(), c.lockStatus(), c.ownerTime(), c.contactLastTime(), now))
                .toList();
        long total = matching.size();
        if (total == 0L) {
            return new CustomerPageView(0L, List.of());
        }
        int fromIndex = Math.min(matching.size(), Math.max(0, (effective.pageNo() - 1) * effective.pageSize()));
        int toIndex = Math.min(matching.size(), fromIndex + effective.pageSize());
        List<CustomerView> pageSlice = matching.subList(fromIndex, toIndex);
        return new CustomerPageView(total, enrichPrimaryContacts(pageSlice));
    }

    @Override
    public List<CustomerView> listExpiringCustomers() {
        CustomerPoolPolicy policy = quotaValidator.getPolicy();
        if (!policy.enabled()) {
            return List.of();
        }
        Instant now = clock.instant();
        return customerQueries.listVisibleUnlockedPrivateCustomers()
                .stream()
                .filter(c -> policy.isExpiringSoon(
                        c.level(), c.dealStatus(), c.lockStatus(), c.ownerTime(), c.contactLastTime(), now))
                .toList();
    }

    @Override
    public int remainingPrivateQuota(long ownerUserId) {
        CustomerPoolPolicy policy = quotaValidator.getPolicy();
        int maxCount = policy.maxOwnerCount();
        if (maxCount <= 0) {
            return Integer.MAX_VALUE;
        }
        long currentOwned = customerRepository.countActivePrivateByOwner(ownerUserId, policy.dealCountInLimit());
        long remaining = Math.max(0L, (long) maxCount - currentOwned);
        return (int) Math.min(Integer.MAX_VALUE, remaining);
    }

    @Override
    public int recycleExpiredCustomers(int batchSize) {
        if (batchSize <= 0) {
            throw new InvalidParameterException("batchSize 必须大于 0");
        }
        CustomerPoolPolicy policy = quotaValidator.lockPolicy();
        if (!policy.enabled()) {
            return 0;
        }
        Instant now = clock.instant();
        int scanLimit = Math.max(batchSize * 4, 200);
        List<CustomerView> candidates = customerQueries.listRecycleCandidates(scanLimit)
                .stream()
                .filter(c -> policy.isExpired(
                        c.level(), c.dealStatus(), c.lockStatus(), c.ownerTime(), c.contactLastTime(), now))
                .limit(batchSize)
                .toList();

        int recycled = 0;
        for (CustomerView candidate : candidates) {
            boolean done = writeTransactions.required(() -> recycleSingleCustomer(candidate.id(), now));
            if (done) {
                recycled++;
            }
        }
        return recycled;
    }

    /** 管理员在配置页手动立即执行一轮公海超期客户回收（每批 100 条，最多 20 批）。 */
    public int recycleExpiredCustomersNow() {
        return dataPermissionApi.callWithSystemBypass(Set.of(BIZ_TYPE_CUSTOMER), () -> {
            int total = 0;
            for (int round = 0; round < 20; round++) {
                int recycled = recycleExpiredCustomers(100);
                total += recycled;
                if (recycled < 100) {
                    break;
                }
            }
            return total;
        });
    }

    private boolean recycleSingleCustomer(long customerId, Instant now) {
        CustomerPoolPolicy latestPolicy = quotaValidator.lockPolicy();
        if (!latestPolicy.enabled()) {
            return false;
        }
        Customer customer = customerRepository.lockById(customerId).orElse(null);
        if (customer == null || customer.ownership().isInPool() || customer.dealStatus() || customer.lockStatus()) {
            return false;
        }
        if (!latestPolicy.isExpired(
                customer.level().name(),
                customer.dealStatus(),
                customer.lockStatus(),
                customer.ownerTime(),
                customer.contactLastTime(),
                now)) {
            return false;
        }
        Long preOwnerId = customer.ownerUserId();
        customer.putBackToPool(AUTO_RECYCLE_REASON, now);
        if (!customerRepository.putBackToPool(customer, 0L, now)) {
            return false;
        }
        clearCollaborationMembers(customer.persistedId());
        ownerRecordPort.appendRecord(
                customer.persistedId(),
                OwnerActionType.AUTO_RECYCLE.code(),
                preOwnerId,
                null,
                0L,
                AUTO_RECYCLE_REASON,
                now);
        return true;
    }

    private void clearCollaborationMembers(long customerId) {
        for (BizMemberDto member : dataPermissionApi.getMembers(BIZ_TYPE_CUSTOMER, customerId)) {
            dataPermissionApi.removeMember(BIZ_TYPE_CUSTOMER, customerId, member.userId());
        }
    }

    private List<CustomerView> enrichPrimaryContacts(List<CustomerView> customers) {
        if (customers.isEmpty()) {
            return List.of();
        }
        List<Long> ids = customers.stream().map(CustomerView::id).toList();
        Map<Long, ContactView> primaryMap = contactQueries.findPrimariesByCustomerIds(ids);
        return customers.stream()
                .map(c -> c.withPrimaryContactAndPermission(primaryMap.get(c.id()), null))
                .toList();
    }

    private List<OwnerRecordView> enrichOwnerRecordUserNames(List<OwnerRecordView> records) {
        if (records.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        for (OwnerRecordView record : records) {
            if (record.fromUserId() != null && record.fromUserId() > 0L) {
                userIds.add(record.fromUserId());
            }
            if (record.toUserId() != null && record.toUserId() > 0L) {
                userIds.add(record.toUserId());
            }
            if (record.operatorUserId() > 0L) {
                userIds.add(record.operatorUserId());
            }
        }
        Map<Long, String> userNames = userIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        u -> u.nickname() != null && !u.nickname().isBlank() ? u.nickname() : u.username()));
        return records.stream()
                .map(r -> r.withUserNames(
                        r.fromUserId() == null ? null : userNames.get(r.fromUserId()),
                        r.toUserId() == null ? null : userNames.get(r.toUserId()),
                        r.operatorUserId() == 0L ? "SYSTEM" : userNames.get(r.operatorUserId())))
                .toList();
    }

    private static boolean matchesFilter(CustomerView customer, CustomerPageQuery query) {
        if (query.level() != null && !query.level().isBlank()
                && !query.level().trim().equalsIgnoreCase(customer.level())) {
            return false;
        }
        if (query.stage() != null && !query.stage().isBlank()
                && !query.stage().trim().equalsIgnoreCase(customer.stage())) {
            return false;
        }
        if (query.countryCode() != null && !query.countryCode().isBlank()
                && !query.countryCode().trim().equalsIgnoreCase(customer.countryCode())) {
            return false;
        }
        if (query.source() != null && !query.source().isBlank()
                && !query.source().trim().equals(customer.source())) {
            return false;
        }
        if (query.keyword() != null && !query.keyword().isBlank()) {
            String kw = query.keyword().trim().toLowerCase(Locale.ROOT);
            boolean nameMatch = customer.name() != null
                    && customer.name().toLowerCase(Locale.ROOT).contains(kw);
            boolean domainMatch = customer.domain() != null
                    && customer.domain().toLowerCase(Locale.ROOT).contains(kw);
            return nameMatch || domainMatch;
        }
        return true;
    }
}
