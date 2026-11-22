package com.codecodify.crm.core.modules.activity.task.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.task.application.dto.ActivityTaskUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.instantChange;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.integerChange;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.longChange;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.stringChange;

/**
 * 待办任务局部更新请求绑定器。
 */
@Component
public class ActivityTaskUpdateBinder {

    public ActivityTaskUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new ActivityTaskUpdateCommand(
                id,
                stringChange(body, "title"),
                stringChange(body, "content"),
                stringChange(body, "taskType"),
                integerChange(body, "priority"),
                instantChange(body, "dueTime"),
                longChange(body, "contactId"));
    }
}
