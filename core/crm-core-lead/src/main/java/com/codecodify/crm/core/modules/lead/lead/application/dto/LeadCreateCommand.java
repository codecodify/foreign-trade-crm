package com.codecodify.crm.core.modules.lead.lead.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 新建外贸线索命令。
 */
public record LeadCreateCommand(
        String name,
        String contactName,
        String contactTitle,
        String email,
        String mobile,
        String whatsapp,
        String website,
        String countryCode,
        String source,
        String productIntent,
        Long ownerUserId,
        Instant contactNextTime,
        String remark) {

    public LeadCreateCommand {
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
