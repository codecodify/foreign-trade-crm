package com.codecodify.crm.core.modules.activity.followup.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 局部更新跟进记录命令。
 */
public record FollowUpUpdateCommand(
        long id,
        FieldChange<String> followUpWay,
        FieldChange<String> content,
        FieldChange<Long> contactId,
        FieldChange<Instant> nextContactTime) {

    public FollowUpUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("followUpWay", followUpWay);
        FieldChange.requireNonNull("content", content);
        FieldChange.requireNullable("contactId", contactId);
        FieldChange.requireNullable("nextContactTime", nextContactTime);
    }
}
