package com.codecodify.crm.core.modules.lead.lead.application.dto;

/**
 * 线索转化前查重命中的疑似撞单客户摘要只读视图。
 */
public record LeadDuplicateMatchView(
        long customerId,
        String customerName,
        String ownershipState,
        Long ownerUserId,
        String ownerNickname,
        String deptName,
        String matchedDimension,
        String maskedMatchedValue,
        boolean exactMatch) {
}
