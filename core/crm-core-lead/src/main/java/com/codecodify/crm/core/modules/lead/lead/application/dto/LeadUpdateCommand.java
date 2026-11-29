package com.codecodify.crm.core.modules.lead.lead.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 局部更新外贸线索命令。
 */
public record LeadUpdateCommand(
        long id,
        FieldChange<String> name,
        FieldChange<String> contactName,
        FieldChange<String> contactTitle,
        FieldChange<String> email,
        FieldChange<String> mobile,
        FieldChange<String> whatsapp,
        FieldChange<String> website,
        FieldChange<String> countryCode,
        FieldChange<String> source,
        FieldChange<String> productIntent,
        FieldChange<Instant> contactNextTime,
        FieldChange<String> remark) {

    public LeadUpdateCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNullable("contactName", contactName);
        FieldChange.requireNullable("contactTitle", contactTitle);
        FieldChange.requireNullable("email", email);
        FieldChange.requireNullable("mobile", mobile);
        FieldChange.requireNullable("whatsapp", whatsapp);
        FieldChange.requireNullable("website", website);
        FieldChange.requireNullable("countryCode", countryCode);
        FieldChange.requireNullable("source", source);
        FieldChange.requireNullable("productIntent", productIntent);
        FieldChange.requireNullable("contactNextTime", contactNextTime);
        FieldChange.requireNullable("remark", remark);
    }
}
