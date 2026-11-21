package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 局部更新客户联系人命令。
 */
public record ContactUpdateCommand(
        long id,
        FieldChange<String> name,
        FieldChange<String> title,
        FieldChange<String> email,
        FieldChange<String> mobile,
        FieldChange<String> whatsapp,
        FieldChange<String> remark) {

    public ContactUpdateCommand {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNullable("title", title);
        FieldChange.requireNullable("email", email);
        FieldChange.requireNullable("mobile", mobile);
        FieldChange.requireNullable("whatsapp", whatsapp);
        FieldChange.requireNullable("remark", remark);
        if (name.supplied() && name.value().isBlank()) {
            throw new InvalidParameterException("name 不能为空白");
        }
    }
}
