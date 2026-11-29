package com.codecodify.crm.core.modules.lead.api.dto;

import java.time.Instant;

/**
 * 跨模块外贸线索只读视图 DTO。
 */
public record LeadDto(
        long id,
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
        int status,
        String disqualifyReason,
        Long customerId,
        Instant transformTime,
        long ownerUserId,
        Long deptId,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime) {
}
