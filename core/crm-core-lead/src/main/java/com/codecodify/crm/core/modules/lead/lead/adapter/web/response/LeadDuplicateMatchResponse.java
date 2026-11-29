package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadDuplicateMatchView;

/**
 * 线索查重命中的疑似撞单客户响应 DTO。
 */
public record LeadDuplicateMatchResponse(
        String customerId,
        String customerName,
        String ownershipState,
        String ownerUserId,
        String ownerNickname,
        String deptName,
        String matchedDimension,
        String maskedMatchedValue,
        boolean exactMatch) {

    public static LeadDuplicateMatchResponse from(LeadDuplicateMatchView view) {
        return new LeadDuplicateMatchResponse(
                Long.toString(view.customerId()),
                view.customerName(),
                view.ownershipState(),
                view.ownerUserId() == null ? null : Long.toString(view.ownerUserId()),
                view.ownerNickname(),
                view.deptName(),
                view.matchedDimension(),
                view.maskedMatchedValue(),
                view.exactMatch());
    }
}
