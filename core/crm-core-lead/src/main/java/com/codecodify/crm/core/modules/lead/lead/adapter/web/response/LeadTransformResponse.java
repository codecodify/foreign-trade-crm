package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadTransformResultView;

/**
 * 线索一键转化为私海客户后的响应 DTO。
 */
public record LeadTransformResponse(
        String leadId,
        String customerId,
        int migratedFollowUpCount) {

    public static LeadTransformResponse from(LeadTransformResultView view) {
        return new LeadTransformResponse(
                Long.toString(view.leadId()),
                Long.toString(view.customerId()),
                view.migratedFollowUpCount());
    }
}
