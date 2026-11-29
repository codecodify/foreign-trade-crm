package com.codecodify.crm.core.modules.lead.lead.application.dto;

/**
 * 线索转化为客户后的结果只读视图。
 */
public record LeadTransformResultView(
        long leadId,
        long customerId,
        int migratedFollowUpCount) {
}
