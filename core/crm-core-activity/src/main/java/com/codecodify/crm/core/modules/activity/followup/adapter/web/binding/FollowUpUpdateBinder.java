package com.codecodify.crm.core.modules.activity.followup.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.activity.followup.application.dto.FollowUpUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.instantChange;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.longChange;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.requireLong;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.requireObjectBody;
import static com.codecodify.crm.core.modules.activity.support.web.binding.ActivityJsonObjectPatchReader.stringChange;

/**
 * 跟进记录局部更新请求绑定器：区分“未传字段 / 显式传 null / 传入新值”。
 */
@Component
public class FollowUpUpdateBinder {

    public FollowUpUpdateCommand bind(JsonNode request) {
        ObjectNode body = requireObjectBody(request);
        long id = requireLong(body, "id");
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        return new FollowUpUpdateCommand(
                id,
                stringChange(body, "followUpWay"),
                stringChange(body, "content"),
                longChange(body, "contactId"),
                instantChange(body, "nextContactTime"));
    }
}
