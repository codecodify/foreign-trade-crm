package com.codecodify.crm.core.modules.activity.followup.adapter.web.request;

import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpCreateCommand;
import com.codecodify.crm.core.modules.activity.support.web.binding.StrictActivityIdDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import tools.jackson.databind.annotation.JsonDeserialize;

import java.time.Instant;

/**
 * 新增销售跟进记录 HTTP 请求体。
 */
public record FollowUpCreateRequest(
        String bizType,

        @NotNull(message = "关联业务记录 ID 不能为空")
        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long bizId,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long customerId,

        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long contactId,

        @NotBlank(message = "跟进方式不能为空")
        String followUpWay,

        @NotBlank(message = "跟进内容不能为空")
        @Size(max = 2_000, message = "跟进内容长度不能超过 2000 个字符")
        String content,

        Instant followUpTime,

        Instant nextContactTime,

        Boolean createNextTask,

        @Size(max = 128, message = "下次任务标题长度不能超过 128 个字符")
        String nextTaskTitle) {

    public FollowUpCreateCommand toCommand() {
        String resolvedBizType = (bizType == null || bizType.isBlank()) ? "customer" : bizType.trim();
        return new FollowUpCreateCommand(
                resolvedBizType,
                bizId,
                customerId,
                contactId,
                followUpWay,
                content,
                followUpTime,
                nextContactTime,
                Boolean.TRUE.equals(createNextTask),
                nextTaskTitle);
    }
}
