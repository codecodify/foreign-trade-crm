package com.codecodify.crm.core.modules.activity.task.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.activity.support.persistence.ActivitySqlLikes;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageQuery;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageView;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskSceneType;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;
import com.codecodify.crm.core.modules.activity.task.application.port.ActivityTaskQueryPort;
import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskStatus;
import com.codecodify.crm.core.modules.activity.task.domain.repository.ActivityTaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 销售待办任务仓储与查询端口的 MyBatis-Plus 持久化实现。
 */
@Repository
@RequiredArgsConstructor
public class ActivityTaskPersistenceAdapter implements ActivityTaskRepository, ActivityTaskQueryPort {

    private final ActivityTaskMapper mapper;

    @Override
    public Optional<ActivityTask> lockById(long id) {
        return Optional.ofNullable(mapper.selectByIdForUpdate(id)).map(ActivityTaskPO::toDomain);
    }

    @Override
    public long create(ActivityTask task, long operator, Instant now) {
        if (task.id() != null) {
            throw new IllegalArgumentException("新建待办任务不能已有 ID");
        }
        ActivityTaskPO row = ActivityTaskPO.fromNew(task, operator, now);
        if (mapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("待办任务插入未返回有效 ID");
        }
        return row.getId();
    }

    @Override
    public boolean update(ActivityTask task, long operator, Instant now) {
        var update = Wrappers.<ActivityTaskPO>lambdaUpdate().eq(ActivityTaskPO::getId, task.persistedId());
        for (var change : task.changes()) {
            switch (change) {
                case TITLE -> update.set(ActivityTaskPO::getTitle, task.title());
                case CONTENT -> update.set(ActivityTaskPO::getContent, task.content());
                case TASK_TYPE -> update.set(ActivityTaskPO::getTaskType, task.taskType().name());
                case PRIORITY -> update.set(ActivityTaskPO::getPriority, task.priority().code());
                case STATUS -> update.set(ActivityTaskPO::getStatus, task.status().code());
                case DUE_TIME -> update.set(ActivityTaskPO::getDueTime, task.dueTime());
                case COMPLETED_TIME -> update.set(ActivityTaskPO::getCompletedTime, task.completedTime());
                case CONTACT_ID -> update.set(ActivityTaskPO::getContactId, task.contactId());
            }
        }
        update.set(ActivityTaskPO::getUpdater, operator).set(ActivityTaskPO::getUpdateTime, now);
        return mapper.update(null, update) > 0;
    }

    @Override
    public boolean delete(long id, long operator, Instant now) {
        return mapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) > 0;
    }

    @Override
    public int transferPendingTasksByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now) {
        return mapper.transferPendingTasksByCustomer(customerId, fromUserId, toUserId, toDeptId, operator, now);
    }

    @Override
    public int rebindCustomerTasks(long sourceCustomerId, long targetCustomerId, long operator, Instant now) {
        return mapper.rebindCustomerTasks(sourceCustomerId, targetCustomerId, operator, now);
    }

    @Override
    public boolean existsActiveByCustomerIdForUpdate(long customerId) {
        return mapper.selectActiveIdByCustomerIdForUpdate(customerId) != null;
    }

    @Override
    public boolean existsActiveByBizForUpdate(String bizType, long bizId) {
        return mapper.selectActiveIdByBizForUpdate(bizType, bizId) != null;
    }

    @Override
    public Optional<ActivityTaskView> getTask(long id) {
        return Optional.ofNullable(mapper.selectRawById(id)).map(ActivityTaskPO::toView);
    }

    @Override
    public ActivityTaskPageView getTaskPage(
            ActivityTaskPageQuery request,
            Long currentUserId,
            Instant now,
            Instant todayStart,
            Instant tomorrowStart) {
        ActivityTaskPageQuery query = request == null ? ActivityTaskPageQuery.defaultQuery() : request;
        LambdaQueryWrapper<ActivityTaskPO> condition = buildTaskQuery(
                query, currentUserId, now, todayStart, tomorrowStart);

        long total = mapper.selectCount(condition);
        if (total == 0L) {
            return new ActivityTaskPageView(0L, List.of());
        }
        Page<ActivityTaskPO> page = mapper.selectPage(
                Page.of(query.pageNo(), query.pageSize(), false),
                condition);
        return new ActivityTaskPageView(
                total,
                page.getRecords().stream().map(ActivityTaskPO::toView).toList());
    }

    @Override
    public long countPendingByAssigneeAndDueWindow(
            long assigneeUserId,
            Instant startInclusive,
            Instant endExclusive) {
        return mapper.countPendingByAssigneeAndDueWindow(assigneeUserId, startInclusive, endExclusive);
    }

    @Override
    public List<ActivityTaskView> listPendingByAssigneeAndDueWindow(
            long assigneeUserId,
            Instant startInclusive,
            Instant endExclusive,
            int offset,
            int limit) {
        return mapper.selectPendingByAssigneeAndDueWindow(
                        assigneeUserId, startInclusive, endExclusive, offset, limit)
                .stream()
                .map(ActivityTaskPO::toView)
                .toList();
    }

    @Override
    public long countPendingByAssignee(long assigneeUserId) {
        return mapper.countPendingByAssignee(assigneeUserId);
    }

    @Override
    public int reassignPendingByAssignee(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now) {
        return mapper.reassignPendingByAssignee(fromUserId, targetUserId, targetDeptId, operator, now);
    }

    private static LambdaQueryWrapper<ActivityTaskPO> buildTaskQuery(
            ActivityTaskPageQuery query,
            Long currentUserId,
            Instant now,
            Instant todayStart,
            Instant tomorrowStart) {
        var condition = Wrappers.<ActivityTaskPO>lambdaQuery();
        ActivityTaskSceneType scene = query.sceneType() == null ? ActivityTaskSceneType.ALL : query.sceneType();

        switch (scene) {
            case ALL -> {
                // 保持数据权限拦截器注入的范围
            }
            case OWNED_BY_ME -> {
                if (currentUserId == null) {
                    condition.apply("1 = 0");
                } else {
                    condition.eq(ActivityTaskPO::getAssigneeUserId, currentUserId);
                }
            }
            case SUBORDINATE -> {
                if (currentUserId == null) {
                    condition.apply("1 = 0");
                } else {
                    condition.ne(ActivityTaskPO::getAssigneeUserId, currentUserId);
                }
            }
            case TODAY -> condition.eq(ActivityTaskPO::getStatus, TaskStatus.PENDING.code())
                    .ge(ActivityTaskPO::getDueTime, todayStart)
                    .lt(ActivityTaskPO::getDueTime, tomorrowStart);
            case OVERDUE -> condition.eq(ActivityTaskPO::getStatus, TaskStatus.PENDING.code())
                    .lt(ActivityTaskPO::getDueTime, now);
        }

        if (query.status() != null) {
            condition.eq(ActivityTaskPO::getStatus, query.status());
        }
        if (query.priority() != null) {
            condition.eq(ActivityTaskPO::getPriority, query.priority());
        }
        if (query.taskType() != null && !query.taskType().isBlank()) {
            condition.eq(ActivityTaskPO::getTaskType, query.taskType());
        }
        if (query.customerId() != null) {
            condition.eq(ActivityTaskPO::getCustomerId, query.customerId());
        }
        if (query.assigneeUserId() != null) {
            condition.eq(ActivityTaskPO::getAssigneeUserId, query.assigneeUserId());
        }
        String pattern = ActivitySqlLikes.containsPattern(query.keyword());
        if (pattern != null) {
            condition.apply("(title LIKE {0} ESCAPE '\\\\' OR content LIKE {0} ESCAPE '\\\\')",
                    pattern, pattern);
        }
        condition.orderByAsc(ActivityTaskPO::getStatus)
                .orderByAsc(ActivityTaskPO::getDueTime)
                .orderByDesc(ActivityTaskPO::getPriority)
                .orderByAsc(ActivityTaskPO::getId);
        return condition;
    }
}
