package com.codecodify.crm.core.modules.activity.task.domain.model;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.ActivityErrorCodes;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * 销售待办任务领域聚合根。
 */
public final class ActivityTask {

    public static final int MAX_TITLE_LENGTH = 128;
    public static final int MAX_CONTENT_LENGTH = 1_000;

    public enum Change {
        TITLE,
        CONTENT,
        TASK_TYPE,
        PRIORITY,
        STATUS,
        DUE_TIME,
        COMPLETED_TIME,
        CONTACT_ID
    }

    private final Long id;
    private String title;
    private String content;
    private TaskType taskType;
    private TaskPriority priority;
    private TaskStatus status;
    private Instant dueTime;
    private Instant completedTime;
    private final String bizType;
    private final Long bizId;
    private final Long customerId;
    private Long contactId;
    private final Long sourceFollowUpId;
    private final long assigneeUserId;
    private final Long deptId;
    private final EnumSet<Change> changes = EnumSet.noneOf(Change.class);

    private ActivityTask(
            Long id,
            String title,
            String content,
            TaskType taskType,
            TaskPriority priority,
            TaskStatus status,
            Instant dueTime,
            Instant completedTime,
            String bizType,
            Long bizId,
            Long customerId,
            Long contactId,
            Long sourceFollowUpId,
            long assigneeUserId,
            Long deptId) {
        this.id = id;
        this.title = requireValidTitle(title);
        this.content = normalizeOptionalContent(content);
        this.taskType = Objects.requireNonNull(taskType, "taskType 不能为空");
        this.priority = Objects.requireNonNull(priority, "priority 不能为空");
        this.status = Objects.requireNonNull(status, "status 不能为空");
        if (dueTime == null) {
            throw new BusinessException(ActivityErrorCodes.TASK_DUE_TIME_INVALID);
        }
        if (assigneeUserId <= 0L) {
            throw new InvalidParameterException("assigneeUserId 必须大于 0");
        }
        this.dueTime = truncateMillis(dueTime);
        this.completedTime = truncateMillis(completedTime);
        this.bizType = bizType;
        this.bizId = bizId;
        this.customerId = customerId;
        this.contactId = contactId;
        this.sourceFollowUpId = sourceFollowUpId;
        this.assigneeUserId = assigneeUserId;
        this.deptId = deptId;
    }

    /** 构造新建的待处理任务。 */
    public static ActivityTask create(
            String title,
            String content,
            TaskType taskType,
            TaskPriority priority,
            Instant dueTime,
            String bizType,
            Long bizId,
            Long customerId,
            Long contactId,
            Long sourceFollowUpId,
            long assigneeUserId,
            Long deptId) {
        return new ActivityTask(
                null,
                title,
                content,
                taskType == null ? TaskType.FOLLOW_UP : taskType,
                priority == null ? TaskPriority.MEDIUM : priority,
                TaskStatus.PENDING,
                dueTime,
                null,
                bizType,
                bizId,
                customerId,
                contactId,
                sourceFollowUpId,
                assigneeUserId,
                deptId);
    }

    /** 从持久化行恢复待办任务聚合根。 */
    public static ActivityTask restore(
            long id,
            String title,
            String content,
            TaskType taskType,
            TaskPriority priority,
            TaskStatus status,
            Instant dueTime,
            Instant completedTime,
            String bizType,
            Long bizId,
            Long customerId,
            Long contactId,
            Long sourceFollowUpId,
            long assigneeUserId,
            Long deptId) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new ActivityTask(
                id,
                title,
                content,
                taskType,
                priority,
                status,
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

    /** 按 FieldChange 局部更新待处理任务的标题、详情、类型、优先级、截止时间与联系人。 */
    public void update(
            FieldChange<String> titleChange,
            FieldChange<String> contentChange,
            FieldChange<String> taskTypeChange,
            FieldChange<Integer> priorityChange,
            FieldChange<Instant> dueTimeChange,
            FieldChange<Long> contactIdChange) {
        this.status.assertEditable();

        titleChange.ifSupplied(rawTitle -> {
            String newTitle = requireValidTitle(rawTitle);
            if (!Objects.equals(this.title, newTitle)) {
                this.title = newTitle;
                this.changes.add(Change.TITLE);
            }
        });
        contentChange.ifSupplied(rawContent -> {
            String newContent = normalizeOptionalContent(rawContent);
            if (!Objects.equals(this.content, newContent)) {
                this.content = newContent;
                this.changes.add(Change.CONTENT);
            }
        });
        taskTypeChange.ifSupplied(rawType -> {
            TaskType newType = TaskType.fromCode(rawType);
            if (this.taskType != newType) {
                this.taskType = newType;
                this.changes.add(Change.TASK_TYPE);
            }
        });
        priorityChange.ifSupplied(rawPriority -> {
            if (rawPriority == null) {
                throw new InvalidParameterException("priority 不能为空");
            }
            TaskPriority newPriority = TaskPriority.fromCode(rawPriority);
            if (this.priority != newPriority) {
                this.priority = newPriority;
                this.changes.add(Change.PRIORITY);
            }
        });
        dueTimeChange.ifSupplied(rawDueTime -> {
            if (rawDueTime == null) {
                throw new BusinessException(ActivityErrorCodes.TASK_DUE_TIME_INVALID);
            }
            Instant truncated = truncateMillis(rawDueTime);
            if (!Objects.equals(this.dueTime, truncated)) {
                this.dueTime = truncated;
                this.changes.add(Change.DUE_TIME);
            }
        });
        contactIdChange.ifSupplied(newContactId -> {
            if (newContactId != null && this.customerId == null) {
                throw new InvalidParameterException("任务未关联客户，不能设置联系人");
            }
            if (!Objects.equals(this.contactId, newContactId)) {
                this.contactId = newContactId;
                this.changes.add(Change.CONTACT_ID);
            }
        });
    }

    /** 将待处理任务标记为已完成。 */
    public void complete(Instant now) {
        this.status.assertCanComplete();
        this.status = TaskStatus.COMPLETED;
        this.completedTime = truncateMillis(Objects.requireNonNull(now, "now 不能为空"));
        this.changes.add(Change.STATUS);
        this.changes.add(Change.COMPLETED_TIME);
    }

    /** 将待处理任务标记为已取消。 */
    public void cancel() {
        this.status.assertCanCancel();
        this.status = TaskStatus.CANCELLED;
        this.changes.add(Change.STATUS);
    }

    public Long id() {
        return id;
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("未持久化任务尚未分配 ID");
        }
        return id;
    }

    public String title() {
        return title;
    }

    public String content() {
        return content;
    }

    public TaskType taskType() {
        return taskType;
    }

    public TaskPriority priority() {
        return priority;
    }

    public TaskStatus status() {
        return status;
    }

    public Instant dueTime() {
        return dueTime;
    }

    public Instant completedTime() {
        return completedTime;
    }

    public String bizType() {
        return bizType;
    }

    public Long bizId() {
        return bizId;
    }

    public Long customerId() {
        return customerId;
    }

    public Long contactId() {
        return contactId;
    }

    public Long sourceFollowUpId() {
        return sourceFollowUpId;
    }

    public long assigneeUserId() {
        return assigneeUserId;
    }

    public Long deptId() {
        return deptId;
    }

    public Set<Change> changes() {
        return changes.isEmpty() ? Set.of() : Collections.unmodifiableSet(EnumSet.copyOf(changes));
    }

    private static String requireValidTitle(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("任务标题 title 不能为空");
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_TITLE_LENGTH) {
            throw new InvalidParameterException("任务标题长度不能超过 " + MAX_TITLE_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static String normalizeOptionalContent(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > MAX_CONTENT_LENGTH) {
            throw new InvalidParameterException("任务说明长度不能超过 " + MAX_CONTENT_LENGTH + " 个字符");
        }
        return trimmed;
    }

    private static Instant truncateMillis(Instant instant) {
        return instant == null ? null : instant.truncatedTo(ChronoUnit.MILLIS);
    }
}
