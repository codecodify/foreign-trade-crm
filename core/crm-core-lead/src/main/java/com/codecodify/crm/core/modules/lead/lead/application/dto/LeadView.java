package com.codecodify.crm.core.modules.lead.lead.application.dto;

import java.time.Instant;

/**
 * 外贸线索只读视图。
 */
public record LeadView(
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
        String ownerUserName,
        Long deptId,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime) {

    public LeadView withOwnerUserName(String resolvedOwnerName) {
        return new LeadView(
                id,
                name,
                contactName,
                contactTitle,
                email,
                mobile,
                whatsapp,
                website,
                countryCode,
                source,
                productIntent,
                status,
                disqualifyReason,
                customerId,
                transformTime,
                ownerUserId,
                resolvedOwnerName,
                deptId,
                contactLastTime,
                contactNextTime,
                remark,
                createTime);
    }
}
