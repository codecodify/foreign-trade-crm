package com.codecodify.crm.core.modules.customer.pool.adapter.web.response;

import com.codecodify.crm.core.modules.customer.pool.application.dto.OwnerRecordView;
import com.codecodify.crm.core.modules.customer.support.web.binding.CustomerHttpIds;

import java.time.Instant;

/**
 * 客户负责人归属变更流水响应 DTO。
 */
public record CustomerOwnerRecordResponse(
        String id,
        String customerId,
        int actionType,
        String fromUserId,
        String fromUserName,
        String toUserId,
        String toUserName,
        String operatorUserId,
        String operatorUserName,
        String reason,
        Instant createTime) {

    public static CustomerOwnerRecordResponse from(OwnerRecordView view) {
        return new CustomerOwnerRecordResponse(
                CustomerHttpIds.format(view.id()),
                CustomerHttpIds.format(view.customerId()),
                view.actionType(),
                CustomerHttpIds.format(view.fromUserId()),
                view.fromUserName(),
                CustomerHttpIds.format(view.toUserId()),
                view.toUserName(),
                Long.toString(view.operatorUserId()),
                view.operatorUserName(),
                view.reason(),
                view.createTime());
    }
}
