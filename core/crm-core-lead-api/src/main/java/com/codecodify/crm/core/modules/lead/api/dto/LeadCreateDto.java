package com.codecodify.crm.core.modules.lead.api.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 跨模块新建外贸线索参数 DTO（供上游询盘 inquiry 模块一键转线索时调用）。
 */
public record LeadCreateDto(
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

    public LeadCreateDto {
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
