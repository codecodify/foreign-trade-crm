package com.codecodify.crm.core.modules.activity.task.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 局部更新销售待办任务命令。
 */
public record ActivityTaskUpdateCommand(
        long id,
        FieldChange<String> title,
        FieldChange<String> content,
        FieldChange<String> taskType,
        FieldChange<Integer> priority,
        FieldChange<Instant> dueTime,
        FieldChange<Long> contactId) {

    public ActivityTaskUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("title", title);
        FieldChange.requireNullable("content", content);
        FieldChange.requireNonNull("taskType", taskType);
        FieldChange.requireNonNull("priority", priority);
        FieldChange.requireNonNull("dueTime", dueTime);
        FieldChange.requireNullable("contactId", contactId);
    }
}
