package com.codecodify.crm.core.modules.customer.pool.application.dto;

import java.time.Instant;

/**
 * 客户负责人归属变更流水只读视图。
 */
public record OwnerRecordView(
        long id,
        long customerId,
        int actionType,
        Long fromUserId,
        String fromUserName,
        Long toUserId,
        String toUserName,
        long operatorUserId,
        String operatorUserName,
        String reason,
        Instant createTime) {

    public OwnerRecordView withUserNames(String fromName, String toName, String operatorName) {
        return new OwnerRecordView(
                id,
                customerId,
                actionType,
                fromUserId,
                fromName,
                toUserId,
                toName,
                operatorUserId,
                operatorName,
                reason,
                createTime);
    }
}
