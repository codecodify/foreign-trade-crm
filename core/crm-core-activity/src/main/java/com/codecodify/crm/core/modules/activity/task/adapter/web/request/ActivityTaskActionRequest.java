package com.codecodify.crm.core.modules.activity.task.adapter.web.request;

import com.codecodify.crm.core.modules.activity.support.web.binding.StrictActivityIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 完成或取消待办任务 HTTP 请求体。
 */
public record ActivityTaskActionRequest(
        @NotNull(message = "任务 ID 不能为空")
        @JsonDeserialize(using = StrictActivityIdDeserializer.class)
        Long id) {
}
