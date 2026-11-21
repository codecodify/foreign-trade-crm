package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 局部更新客户资料命令，使用 {@link FieldChange} 区分未传、清空为 null 与设值。
 */
public record CustomerUpdateCommand(
        long id,
        FieldChange<String> name,
        FieldChange<String> website,
        FieldChange<String> countryCode,
        FieldChange<String> level,
        FieldChange<String> stage,
        FieldChange<String> source,
        FieldChange<String> tags,
        FieldChange<Instant> contactNextTime,
        FieldChange<String> remark) {

    public CustomerUpdateCommand {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNullable("website", website);
        FieldChange.requireNullable("countryCode", countryCode);
        FieldChange.requireNonNull("level", level);
        FieldChange.requireNonNull("stage", stage);
        FieldChange.requireNullable("source", source);
        FieldChange.requireNullable("tags", tags);
        FieldChange.requireNullable("contactNextTime", contactNextTime);
        FieldChange.requireNullable("remark", remark);
        if (name.supplied() && name.value().isBlank()) {
            throw new InvalidParameterException("name 不能为空白");
        }
        if (level.supplied() && level.value().isBlank()) {
            throw new InvalidParameterException("level 不能为空白");
        }
        if (stage.supplied() && stage.value().isBlank()) {
            throw new InvalidParameterException("stage 不能为空白");
        }
    }
}
