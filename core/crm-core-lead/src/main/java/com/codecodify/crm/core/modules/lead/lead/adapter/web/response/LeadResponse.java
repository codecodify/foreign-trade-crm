package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadView;

import java.time.Instant;

/**
 * 外贸线索详情与列表条目响应 DTO。
 */
public record LeadResponse(
        String id,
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
        String customerId,
        Instant transformTime,
        String ownerUserId,
        String ownerUserName,
        String deptId,
        Instant contactLastTime,
        Instant contactNextTime,
        String remark,
        Instant createTime) {

    public static LeadResponse from(LeadView view) {
        return new LeadResponse(
                Long.toString(view.id()),
                view.name(),
                view.contactName(),
                view.contactTitle(),
                view.email(),
                view.mobile(),
                view.whatsapp(),
                view.website(),
                view.countryCode(),
                view.source(),
                view.productIntent(),
                view.status(),
                view.disqualifyReason(),
                view.customerId() == null ? null : Long.toString(view.customerId()),
                view.transformTime(),
                Long.toString(view.ownerUserId()),
                view.ownerUserName(),
                view.deptId() == null ? null : Long.toString(view.deptId()),
                view.contactLastTime(),
                view.contactNextTime(),
                view.remark(),
                view.createTime());
    }
}
