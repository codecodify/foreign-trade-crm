package com.codecodify.crm.core.modules.activity.followup.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.api.FollowUpBizTargetHandler;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpCreateCommand;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageQuery;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPageView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpPlanStatisticsView;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpUpdateCommand;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpView;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpQueryPort;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpTaskCreationPort;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUp;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpTarget;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpWay;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.support.audit.ActivityAuditOperatorResolver;
import com.codecodify.crm.core.modules.activity.support.transaction.ActivityWriteTransactions;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.DataScopeDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 销售跟进记录应用服务：
 * 承接跟进记录增删改查、联动 {@link CustomerApi#recordCustomerFollowUp} 推进客户最近跟进时间与下次联系时间、
 * 一键派生下次跟进任务以及跨模块线索转客户时的跟进记录迁移。
 */
@Service
@RequiredArgsConstructor
public class FollowUpApplicationService {

    private static final String PERM_FOLLOW_UP_UPDATE = "activity:follow-up:update";
    private static final String PERM_FOLLOW_UP_DELETE = "activity:follow-up:delete";
    private static final String PERM_FOLLOW_UP_QUERY = "activity:follow-up:query";

    private final FollowUpRepository followUpRepository;
    private final FollowUpQueryPort followUpQueries;
    private final Optional<FollowUpTaskCreationPort> taskCreationPort;
    private final List<FollowUpBizTargetHandler> bizTargetHandlers;
    private final FollowUpTargetAuthorizer targetAuthorizer;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final UserApi userApi;
    private final DataPermissionApi dataPermissionApi;
    private final ActivityAuditOperatorResolver operatorResolver;
    private final ActivityWriteTransactions writeTransactions;
    private final Clock clock;

    /**
     * 新增跟进记录：
     * 校验目标客户在私海且具备写权限、写入跟进记录、同事务回调 CustomerApi 推进客户跟进时间，
     * 并在指定了 nextContactTime 且 createNextTask 为 true 时派生下次联系待办任务。
     */
    public long createFollowUp(FollowUpCreateCommand command) {
        Objects.requireNonNull(command, "FollowUpCreateCommand 不能为空");
        FollowUpBizType bizType = FollowUpBizType.fromCode(command.bizType());
        FollowUpWay way = FollowUpWay.fromCode(command.followUpWay());
        FollowUpTarget target = new FollowUpTarget(
                bizType, command.bizId(), command.customerId(), command.contactId());
        var operatorCtx = targetAuthorizer.resolveCurrentOperator();

        return writeTransactions.required(() -> {
            String targetName = targetAuthorizer.lockAndValidateTargetWritable(target);
            Instant now = clock.instant();
            Instant effectiveFollowUpTime = command.followUpTime() == null ? now : command.followUpTime();

            FollowUp followUp = FollowUp.create(
                    target,
                    way,
                    command.content(),
                    effectiveFollowUpTime,
                    command.nextContactTime(),
                    operatorCtx.userId(),
                    operatorCtx.deptId());

            if (bizType != FollowUpBizType.CUSTOMER) {
                for (FollowUpBizTargetHandler handler : bizTargetHandlers) {
                    if (bizType.code().equalsIgnoreCase(handler.bizType())) {
                        String handledName = handler.validateAndRecordFollowUp(
                                followUp.bizId(),
                                followUp.followUpTime(),
                                followUp.nextContactTime());
                        if (targetName == null) {
                            targetName = handledName;
                        }
                    }
                }
            }

            long followUpId = followUpRepository.create(followUp, operatorCtx.userId(), now);

            // 若关联了客户，同事务推进客户的 contact_last_time 与 contact_next_time（重置公海自动回收倒计时）
            if (followUp.customerId() != null) {
                customerApi.recordCustomerFollowUp(
                        followUp.customerId(),
                        followUp.followUpTime(),
                        followUp.nextContactTime());
            }

            // 若填写了下次联系时间且要求自动派生待办任务，同事务生成待办
            if (command.createNextTask() && followUp.nextContactTime() != null) {
                String taskTitle = command.nextTaskTitle() != null
                        ? command.nextTaskTitle()
                        : buildDefaultNextTaskTitle(targetName);
                taskCreationPort.ifPresent(port -> port.createNextFollowUpTask(
                        followUpId,
                        followUp.bizType().code(),
                        followUp.bizId(),
                        followUp.customerId(),
                        followUp.contactId(),
                        taskTitle,
                        followUp.content(),
                        followUp.nextContactTime(),
                        operatorCtx.userId(),
                        operatorCtx.deptId()));
            }
            return followUpId;
        });
    }

    /** 局部更新跟进记录（仅记录创建人或覆盖该部门的上级主管/老板可操作）。 */
    public boolean updateFollowUp(FollowUpUpdateCommand command) {
        Objects.requireNonNull(command, "FollowUpUpdateCommand 不能为空");
        return writeTransactions.required(() -> {
            FollowUp followUp = followUpRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_NOT_FOUND));
            targetAuthorizer.assertAuthorOrSupervisor(followUp, PERM_FOLLOW_UP_UPDATE);
            targetAuthorizer.validateTargetWritable(followUp.target());

            if (command.contactId().supplied() && command.contactId().orElseNull() != null) {
                targetAuthorizer.validateContactBelongsToTargetCustomer(
                        followUp.customerId(), command.contactId().orElseNull());
            }

            followUp.update(
                    command.followUpWay(),
                    command.content(),
                    command.contactId(),
                    command.nextContactTime());

            if (!followUp.changes().isEmpty()) {
                Instant now = clock.instant();
                long operator = operatorResolver.resolve();
                if (!followUpRepository.update(followUp, operator, now)) {
                    throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_NOT_FOUND);
                }
                if (followUp.customerId() != null
                        && followUp.changes().contains(FollowUp.Change.NEXT_CONTACT_TIME)
                        && followUp.nextContactTime() != null) {
                    customerApi.recordCustomerFollowUp(
                            followUp.customerId(),
                            followUp.followUpTime(),
                            followUp.nextContactTime());
                }
            }
            return true;
        });
    }

    /** 逻辑删除跟进记录（仅记录创建人或覆盖该部门的上级主管/老板可操作）。 */
    public void deleteFollowUp(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            FollowUp followUp = followUpRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_NOT_FOUND));
            targetAuthorizer.assertAuthorOrSupervisor(followUp, PERM_FOLLOW_UP_DELETE);
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!followUpRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_NOT_FOUND);
            }
        });
    }

    /** 查询单条跟进记录详情（校验所属客户的读权限）。 */
    @Transactional(readOnly = true)
    public FollowUpView getFollowUp(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FollowUpView view = followUpQueries.getFollowUp(id)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.FOLLOW_UP_NOT_FOUND));
        targetAuthorizer.checkCustomerFollowUpReadable(view.customerId());
        return enrichFollowUpViews(List.of(view)).getFirst();
    }

    /** 按业务对象或客户分页查询跟进时间轴（校验所属客户的读权限）。 */
    @Transactional(readOnly = true)
    public FollowUpPageView getFollowUpPage(FollowUpPageQuery query) {
        Objects.requireNonNull(query, "FollowUpPageQuery 不能为空");
        if (query.bizType() == null && query.customerId() == null) {
            throw new InvalidParameterException("分页查询跟进记录必须指定 customerId 或 bizType+bizId");
        }
        FollowUpBizType normalizedType = query.bizType() == null ? null : FollowUpBizType.fromCode(query.bizType());
        if (normalizedType != null && query.bizId() == null) {
            throw new InvalidParameterException("指定 bizType 时必须同时指定 bizId");
        }
        Long targetCustomerId = query.customerId() != null
                ? query.customerId()
                : (normalizedType == FollowUpBizType.CUSTOMER ? query.bizId() : null);
        targetAuthorizer.checkCustomerFollowUpReadable(targetCustomerId);

        if (query.followUpWay() != null && !query.followUpWay().isBlank()) {
            FollowUpWay.fromCode(query.followUpWay());
        }
        FollowUpPageQuery normalizedQuery = new FollowUpPageQuery(
                query.pageNo(),
                query.pageSize(),
                normalizedType == null ? null : normalizedType.code(),
                query.bizId(),
                targetCustomerId,
                query.contactId(),
                query.followUpWay() == null || query.followUpWay().isBlank()
                        ? null
                        : FollowUpWay.fromCode(query.followUpWay()).name(),
                query.keyword());

        FollowUpPageView page = followUpQueries.getFollowUpPage(normalizedQuery);
        if (page.items().isEmpty()) {
            return page;
        }
        return new FollowUpPageView(page.total(), enrichFollowUpViews(page.items()));
    }

    /** 供跨模块 ActivityApi 按业务对象查询跟进记录列表。 */
    @Transactional(readOnly = true)
    public List<FollowUpView> listFollowUpsByBizRaw(String bizType, long bizId) {
        if (bizType == null || bizType.isBlank() || bizId <= 0L) {
            return List.of();
        }
        FollowUpBizType parsedType = FollowUpBizType.fromCode(bizType);
        return followUpQueries.listByBiz(parsedType.code(), bizId);
    }

    /** 供跨模块 ActivityApi 在线索转化为客户（或业务对象归并）时批量迁移跟进记录。 */
    public int migrateFollowUps(
            String sourceBizType,
            long sourceBizId,
            String targetBizType,
            long targetBizId,
            Long targetCustomerId) {
        FollowUpBizType srcType = FollowUpBizType.fromCode(sourceBizType);
        FollowUpBizType dstType = FollowUpBizType.fromCode(targetBizType);
        if (sourceBizId <= 0L || targetBizId <= 0L) {
            throw new InvalidParameterException("sourceBizId 与 targetBizId 必须大于 0");
        }
        if (srcType == dstType && sourceBizId == targetBizId) {
            throw new BusinessException(ActivityErrorCodes.FOLLOW_UP_MIGRATE_TARGET_INVALID);
        }
        Long resolvedCustomerId = dstType == FollowUpBizType.CUSTOMER ? targetBizId : targetCustomerId;
        if (resolvedCustomerId != null) {
            customerApi.validateCustomerExists(resolvedCustomerId);
        }
        return writeTransactions.required(() -> followUpRepository.migrateByBiz(
                srcType,
                sourceBizId,
                dstType,
                targetBizId,
                resolvedCustomerId,
                operatorResolver.resolve(),
                clock.instant()));
    }

    /** 供跨模块 ActivityApi 统计指定员工在给定时间区间内的有效跟进次数。 */
    @Transactional(readOnly = true)
    public long countFollowUpsByOwner(long ownerUserId, Instant startTime, Instant endTime) {
        if (ownerUserId <= 0L) {
            return 0L;
        }
        return followUpQueries.countByOwnerAndTimeRange(ownerUserId, startTime, endTime);
    }

    /**
     * 供跨模块 ActivityApi 统计指定时间区间内到期的跟进计划与其中已完成的数量。
     * 跟进记录表不会由数据权限拦截器自动过滤，这里先解析当前登录用户的跟进数据范围，再按与拦截器一致的规则限定：
     * 记录人是本人，或记录人当时的所属部门在范围内。不具备跟进查询权限时抛出访问拒绝。
     */
    @Transactional(readOnly = true)
    public FollowUpPlanStatisticsView getFollowUpStatisticsRaw(Instant startTime, Instant endTime) {
        if (startTime == null || endTime == null || !startTime.isBefore(endTime)) {
            throw new InvalidParameterException("统计时间区间无效：startTime 必须早于 endTime");
        }
        DataScopeDto scope = dataPermissionApi.resolveDataScope(PERM_FOLLOW_UP_QUERY);
        if (!scope.permitted()) {
            throw new AccessDeniedException("缺少数据访问功能权限：" + PERM_FOLLOW_UP_QUERY);
        }
        // 全部数据范围传 null，SQL 不再按记录人过滤
        Collection<Long> deptIds = scope.allAccess() ? null : scope.deptIds();
        return followUpQueries.getPlanStatistics(startTime, endTime, scope.currentUserId(), deptIds);
    }

    /**
     * 供跨模块 ActivityApi 在上游写事务内加锁检查指定业务单据（如线索、商机）名下是否仍有未删除的跟进记录或待办任务。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean hasActiveBizReferenceForUpdate(String bizType, long bizId) {
        if (bizType == null || bizType.isBlank() || bizId <= 0L) {
            return false;
        }
        String normalized = FollowUpBizType.fromCode(bizType).code();
        return followUpRepository.existsActiveByBizForUpdate(normalized, bizId)
                || taskCreationPort.map(port -> port.existsActiveTaskByBizForUpdate(normalized, bizId)).orElse(false);
    }

    private List<FollowUpView> enrichFollowUpViews(List<FollowUpView> views) {
        if (views.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        Map<Long, String> contactNames = new HashMap<>();
        for (FollowUpView view : views) {
            if (view.ownerUserId() > 0L) {
                userIds.add(view.ownerUserId());
            }
            if (view.contactId() != null && !contactNames.containsKey(view.contactId())) {
                String name = contactApi.getContact(view.contactId())
                        .map(ContactDto::name)
                        .orElse(null);
                contactNames.put(view.contactId(), name);
            }
        }
        Map<Long, String> userNames = userIds.isEmpty()
                ? Map.of()
                : userApi.getUsers(userIds).stream()
                .collect(Collectors.toMap(
                        UserDto::id,
                        u -> u.nickname() != null && !u.nickname().isBlank() ? u.nickname() : u.username()));

        return views.stream()
                .map(v -> v.withEnrichment(
                        v.contactId() == null ? null : contactNames.get(v.contactId()),
                        userNames.get(v.ownerUserId())))
                .toList();
    }

    private static String buildDefaultNextTaskTitle(String customerName) {
        if (customerName == null || customerName.isBlank()) {
            return "客户定期跟进回访";
        }
        String candidate = "跟进客户：" + customerName.trim();
        return candidate.length() <= 128 ? candidate : candidate.substring(0, 128);
    }
}
