package com.codecodify.crm.core.modules.activity.task.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskView;
import com.codecodify.crm.core.modules.activity.task.domain.model.ActivityTask;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskPriority;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskStatus;
import com.codecodify.crm.core.modules.activity.task.domain.model.TaskType;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 销售待办任务持久化对象，对应 {@code crm_activity_task} 表。
 * 负责与领域对象 {@link ActivityTask} 及只读视图 {@link ActivityTaskView} 之间的相互转换。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_activity_task")
public class ActivityTaskPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private String title;

    private String content;

    private String taskType;

    private Integer priority;

    private Integer status;

    private Instant dueTime;

    private Instant completedTime;

    private String bizType;

    private Long bizId;

    private Long customerId;

    private Long contactId;

    private Long sourceFollowUpId;

    private Long assigneeUserId;

    private Long deptId;

    private Long creator;

    private Instant createTime;

    private Long updater;

    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static ActivityTaskPO fromNew(ActivityTask task, long operator, Instant now) {
        var po = new ActivityTaskPO();
        po.setTitle(task.title());
        po.setContent(task.content());
        po.setTaskType(task.taskType().name());
        po.setPriority(task.priority().code());
        po.setStatus(task.status().code());
        po.setDueTime(task.dueTime());
        po.setCompletedTime(task.completedTime());
        po.setBizType(task.bizType());
        po.setBizId(task.bizId());
        po.setCustomerId(task.customerId());
        po.setContactId(task.contactId());
        po.setSourceFollowUpId(task.sourceFollowUpId());
        po.setAssigneeUserId(task.assigneeUserId());
        po.setDeptId(task.deptId());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    ActivityTask toDomain() {
        return ActivityTask.restore(
                id,
                title,
                content,
                TaskType.fromCodeOrDefault(taskType),
                TaskPriority.fromCodeOrDefault(priority),
                TaskStatus.fromCode(status == null ? 0 : status),
                dueTime,
                completedTime,
                bizType,
                bizId,
                customerId,
                contactId,
                sourceFollowUpId,
                assigneeUserId,
                deptId);
    }

    ActivityTaskView toView() {
        return new ActivityTaskView(
                id,
                title,
                content,
                taskType,
                priority == null ? TaskPriority.MEDIUM.code() : priority,
                status == null ? TaskStatus.PENDING.code() : status,
                dueTime,
                completedTime,
                bizType,
                bizId,
                customerId,
                null,
                contactId,
                null,
                sourceFollowUpId,
                assigneeUserId,
                null,
                deptId,
                createTime);
    }
}
