package com.codecodify.crm.core.modules.activity.task.application.port;

import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageQuery;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskPageView;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 待办任务只读查询端口。
 */
public interface ActivityTaskQueryPort {

    /** 按主键查询未删除的待办任务。 */
    Optional<ActivityTaskView> getTask(long id);

    /** 分页查询待办任务列表（受数据权限拦截器与场景过滤）。 */
    ActivityTaskPageView getTaskPage(
            ActivityTaskPageQuery query,
            Long currentUserId,
            Instant now,
            Instant todayStart,
            Instant tomorrowStart);

    /** 统计指定执行人在 [startInclusive, endExclusive) 时间区间内到期的待处理任务数量（供提醒中心使用）。 */
    long countPendingByAssigneeAndDueWindow(
            long assigneeUserId,
            Instant startInclusive,
            Instant endExclusive);

    /** 分页查询指定执行人在 [startInclusive, endExclusive) 时间区间内到期的待处理任务（按 due_time 升序）。 */
    List<ActivityTaskView> listPendingByAssigneeAndDueWindow(
            long assigneeUserId,
            Instant startInclusive,
            Instant endExclusive,
            int offset,
            int limit);
}
