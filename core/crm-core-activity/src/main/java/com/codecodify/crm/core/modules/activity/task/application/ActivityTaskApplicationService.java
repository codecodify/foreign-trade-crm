package com.codecodify.crm.core.modules.activity.task.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;
import com.codecodify.crm.core.modules.activity.api.FollowUpBizTargetHandler;
import com.codecodify.crm.core.modules.activity.followup.application.port.FollowUpTaskCreationPort;
import com.codecodify.crm.core.modules.activity.followup.domain.model.FollowUpBizType;
import com.codecodify.crm.core.modules.activity.followup.domain.repository.FollowUpRepository;
import com.codecodify.crm.core.modules.activity.support.audit.ActivityAuditOperatorResolver;
import com.codecodify.crm.core.modules.activity.support.transaction.ActivityWriteTransactions;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskCreateCommand;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageQuery;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageView;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskUpdateCommand;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;
import com.codecodify.crm.core.modules.activity.task.application.port.ActivityTaskQueryPort;
import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskPriority;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskStatus;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskType;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 销售待办任务应用服务：
 * 负责任务新建、局部更新、完成、取消、逻辑删除、分页查询、写跟进自动生成待办，
 * 以及客户转移/合并时的未完成待办交接与归并。
 */
@Service
@RequiredArgsConstructor
public class ActivityTaskApplicationService implements FollowUpTaskCreationPort {

    private static final String PERM_TASK_UPDATE = "activity:task:update";
    private static final String PERM_TASK_DELETE = "activity:task:delete";

    private final ActivityTaskRepository taskRepository;
    private final ActivityTaskQueryPort taskQueries;
    private final FollowUpRepository followUpRepository;
    private final List<FollowUpBizTargetHandler> bizTargetHandlers;
    private final TaskAccessAuthorizer accessAuthorizer;
    private final CustomerApi customerApi;
    private final ContactApi contactApi;
    private final UserApi userApi;
    private final ActivityAuditOperatorResolver operatorResolver;
    private final ActivityWriteTransactions writeTransactions;
    private final Clock clock;

    /** 新建销售待办任务。 */
    public long createTask(ActivityTaskCreateCommand command) {
        Objects.requireNonNull(command, "ActivityTaskCreateCommand 不能为空");
        TaskType taskType = TaskType.fromCodeOrDefault(command.taskType());
        TaskPriority priority = TaskPriority.fromCodeOrDefault(command.priority());
        String normalizedBizType = (command.bizType() == null || command.bizType().isBlank())
                ? (command.customerId() != null ? FollowUpBizType.CUSTOMER.code() : null)
                : FollowUpBizType.fromCode(command.bizType()).code();
        Long resolvedCustomerId = command.customerId() != null
                ? command.customerId()
                : (FollowUpBizType.CUSTOMER.code().equals(normalizedBizType) ? command.bizId() : null);
        Long resolvedBizId = command.bizId() != null ? command.bizId() : resolvedCustomerId;

        var assignee = accessAuthorizer.resolveAndValidateAssignee(command.assigneeUserId());

        return writeTransactions.required(() -> {
            accessAuthorizer.lockAndValidateCustomerAndContactIfPresent(resolvedCustomerId, command.contactId());
            if (normalizedBizType != null && !FollowUpBizType.CUSTOMER.code().equals(normalizedBizType)) {
                if (resolvedBizId == null) {
                    throw new InvalidParameterException("指定业务类型时必须同时指定关联业务记录 ID");
                }
                for (FollowUpBizTargetHandler handler : bizTargetHandlers) {
                    if (normalizedBizType.equalsIgnoreCase(handler.bizType())) {
                        handler.lockAndValidateTargetWritable(resolvedBizId);
                    }
                }
            }
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            ActivityTask task = ActivityTask.create(
                    command.title(),
                    command.content(),
                    taskType,
                    priority,
                    command.dueTime(),
                    normalizedBizType,
                    resolvedBizId,
                    resolvedCustomerId,
                    command.contactId(),
                    null,
                    assignee.assigneeUserId(),
                    assignee.deptId());
            return taskRepository.create(task, operator, now);
        });
    }

    @Override
    public long createNextFollowUpTask(
            long sourceFollowUpId,
            String bizType,
            long bizId,
            Long customerId,
            Long contactId,
            String title,
            String content,
            Instant dueTime,
            long assigneeUserId,
            Long deptId) {
        ActivityTask task = ActivityTask.create(
                title,
                content,
                TaskType.FOLLOW_UP,
                TaskPriority.MEDIUM,
                dueTime,
                bizType,
                bizId,
                customerId,
                contactId,
                sourceFollowUpId,
                assigneeUserId,
                deptId);
        return taskRepository.create(task, assigneeUserId, clock.instant());
    }

    @Override
    public boolean existsActiveTaskByBizForUpdate(String bizType, long bizId) {
        return taskRepository.existsActiveByBizForUpdate(bizType, bizId);
    }

    /** 局部更新待处理任务。 */
    public boolean updateTask(ActivityTaskUpdateCommand command) {
        Objects.requireNonNull(command, "ActivityTaskUpdateCommand 不能为空");
        return writeTransactions.required(() -> {
            ActivityTask task = taskRepository.lockById(command.id())
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND));
            accessAuthorizer.assertAssigneeOrSupervisor(task, PERM_TASK_UPDATE);
            if (command.contactId().supplied() && command.contactId().orElseNull() != null) {
                accessAuthorizer.validateCustomerAndContactIfPresent(
                        task.customerId(), command.contactId().orElseNull());
            }
            task.update(
                    command.title(),
                    command.content(),
                    command.taskType(),
                    command.priority(),
                    command.dueTime(),
                    command.contactId());
            if (!task.changes().isEmpty()) {
                if (!taskRepository.update(task, operatorResolver.resolve(), clock.instant())) {
                    throw new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND);
                }
            }
            return true;
        });
    }

    /** 将待办任务标记为已完成。 */
    public void completeTask(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            ActivityTask task = taskRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND));
            accessAuthorizer.assertAssigneeOrSupervisor(task, PERM_TASK_UPDATE);
            Instant now = clock.instant();
            task.complete(now);
            if (!taskRepository.update(task, operatorResolver.resolve(), now)) {
                throw new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND);
            }
        });
    }

    /** 将待办任务标记为已取消。 */
    public void cancelTask(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            ActivityTask task = taskRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND));
            accessAuthorizer.assertAssigneeOrSupervisor(task, PERM_TASK_UPDATE);
            task.cancel();
            if (!taskRepository.update(task, operatorResolver.resolve(), clock.instant())) {
                throw new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND);
            }
        });
    }

    /** 逻辑删除待办任务（仅执行人本人或上级主管可操作）。 */
    public void deleteTask(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        writeTransactions.required(() -> {
            ActivityTask task = taskRepository.lockById(id)
                    .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND));
            accessAuthorizer.assertAssigneeOrSupervisor(task, PERM_TASK_DELETE);
            Instant now = clock.instant().truncatedTo(ChronoUnit.MILLIS);
            if (!taskRepository.delete(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND);
            }
        });
    }

    /** 查询单条待办任务详情。 */
    @Transactional(readOnly = true)
    public ActivityTaskView getTask(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        ActivityTaskView view = taskQueries.getTask(id)
                .orElseThrow(() -> new BusinessException(ActivityErrorCodes.TASK_NOT_FOUND));
        accessAuthorizer.checkTaskReadable(view);
        return enrichTaskViews(List.of(view)).getFirst();
    }

    /** 分页查询待办任务列表（受数据权限拦截器与场景过滤）。 */
    @Transactional(readOnly = true)
    public ActivityTaskPageView getTaskPage(ActivityTaskPageQuery query) {
        ActivityTaskPageQuery effective = query == null ? ActivityTaskPageQuery.defaultQuery() : query;
        if (effective.status() != null) {
            TaskStatus.fromCode(effective.status());
        }
        if (effective.priority() != null) {
            TaskPriority.fromCode(effective.priority());
        }
        String normalizedTaskType = (effective.taskType() == null || effective.taskType().isBlank())
                ? null
                : TaskType.fromCode(effective.taskType()).name();
        ActivityTaskPageQuery normalizedQuery = new ActivityTaskPageQuery(
                effective.pageNo(),
                effective.pageSize(),
                effective.sceneType(),
                effective.status(),
                effective.priority(),
                normalizedTaskType,
                effective.customerId(),
                effective.assigneeUserId(),
                effective.keyword());

        Instant now = clock.instant();
        var todayWindow = accessAuthorizer.resolveTodayWindow(now);
        ActivityTaskPageView page = taskQueries.getTaskPage(
                normalizedQuery,
                accessAuthorizer.currentUserIdOrNull(),
                now,
                todayWindow.todayStart(),
                todayWindow.tomorrowStart());
        if (page.items().isEmpty()) {
            return page;
        }
        return new ActivityTaskPageView(page.total(), enrichTaskViews(page.items()));
    }

    /** 供 CustomerHandoverParticipant 在客户转移时同步移交该客户下原负责人的未完成待办任务。 */
    public void handleCustomerTransferred(long customerId, Long fromUserId, long toUserId, Long toDeptId) {
        writeTransactions.required(() -> taskRepository.transferPendingTasksByCustomer(
                customerId,
                fromUserId,
                toUserId,
                toDeptId,
                operatorResolver.resolve(),
                clock.instant()));
    }

    /** 供 CustomerHandoverParticipant 在主管合并客户时同事务归并源客户名下的全部跟进记录与待办任务。 */
    public void handleCustomerMerged(long sourceCustomerId, long targetCustomerId) {
        writeTransactions.required(() -> {
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            followUpRepository.rebindCustomerFollowUps(sourceCustomerId, targetCustomerId, operator, now);
            taskRepository.rebindCustomerTasks(sourceCustomerId, targetCustomerId, operator, now);
        });
    }

    private List<ActivityTaskView> enrichTaskViews(List<ActivityTaskView> views) {
        if (views.isEmpty()) {
            return List.of();
        }
        Set<Long> userIds = new HashSet<>();
        Set<Long> customerIds = new HashSet<>();
        Map<Long, String> contactNames = new HashMap<>();

        for (ActivityTaskView view : views) {
            if (view.assigneeUserId() > 0L) {
                userIds.add(view.assigneeUserId());
            }
            if (view.customerId() != null && view.customerId() > 0L) {
                customerIds.add(view.customerId());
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
        Map<Long, String> customerNames = customerIds.isEmpty()
                ? Map.of()
                : customerApi.getCustomers(customerIds).stream()
                .collect(Collectors.toMap(CustomerDto::id, CustomerDto::name));

        return views.stream()
                .map(v -> v.withEnrichment(
                        v.customerId() == null ? null : customerNames.get(v.customerId()),
                        v.contactId() == null ? null : contactNames.get(v.contactId()),
                        userNames.get(v.assigneeUserId())))
                .toList();
    }
}
