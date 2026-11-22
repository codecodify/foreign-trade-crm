package com.codecodify.crm.core.modules.activity.task.adapter.web.request;

import com.codecodify.crm.core.modules.activity.support.web.binding.StrictActivityIdDeserializer;
import com.codecodify.crm.core.modules.activity.support.web.binding.StrictActivityIntegerDeserializer;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskCreateCommand;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;

/**
 * 新建销售待办任务 HTTP 请求体。
 */
public record ActivityTaskCreateRequest(
        @NotBlank(message = "任务标题不能为空")
        @Size(max = 128, message = "任务标题长度不能超过 128 个字符")
        String title,

        @Size(max = 1_000, message = "任务说明长度不能超过 1000 个字符")
        String content,

        String taskType,

        @JsonDeserialize(using = StrictActivityIntegerDeserializer.class)
        Integer priority,

        @NotNull(message = "计划截止时间不能为空")
        Instant dueTime,

        String bizType,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long bizId,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long customerId,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long contactId,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long assigneeUserId) {

    public ActivityTaskCreateCommand toCommand() {
        return new ActivityTaskCreateCommand(
                title,
                content,
                taskType,
                priority,
                dueTime,
                bizType,
                bizId,
                customerId,
                contactId,
                assigneeUserId);
    }
}
