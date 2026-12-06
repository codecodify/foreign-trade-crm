package com.codecodify.crm.core.modules.activity.task.domain.repository;

import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;

import java.time.Instant;
import java.util.Optional;

/**
 * 销售待办任务聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface ActivityTaskRepository {

    /** 按主键加行锁读取未删除的待办任务。 */
    Optional<ActivityTask> lockById(long id);

    /** 插入新建待办任务并返回雪花 ID。 */
    long create(ActivityTask task, long operator, Instant now);

    /** 按变更字段集更新待办任务，无有效行时返回 false。 */
    boolean update(ActivityTask task, long operator, Instant now);

    /** 逻辑删除待办任务并写入删除审计，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /**
     * 客户转移时将该客户下原负责人尚未完成的待办任务（status = PENDING）批量转交给新负责人。
     */
    int transferPendingTasksByCustomer(
            long customerId,
            Long fromUserId,
            long toUserId,
            Long toDeptId,
            long operator,
            Instant now);

    /**
     * 客户合并时将被合并源客户名下的全部未删除待办任务归并至保留主客户。
     */
    int rebindCustomerTasks(long sourceCustomerId, long targetCustomerId, long operator, Instant now);

    /** 加锁检查指定客户下是否存在未删除的待办任务（供删除客户前的关联检查使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 加锁检查指定业务对象（bizType + bizId）下是否存在未删除的待办任务（供删除业务单据前的关联检查使用）。 */
    boolean existsActiveByBizForUpdate(String bizType, long bizId);

    /** 统计指定执行人名下处于待处理（status = 0）状态的任务数。 */
    long countPendingByAssignee(long assigneeUserId);

    /** 员工离职交接时将被交接人名下全部未完成待办任务批量转给接收人。 */
    int reassignPendingByAssignee(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now);
}
