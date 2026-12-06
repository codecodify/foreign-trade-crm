package com.codecodify.crm.core.modules.system.api.handover;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 员工离职工作交接请求参数。
 */
public record UserOffboardingHandoverRequest(
        long fromUserId,
        long targetUserId,
        Long targetDeptId,
        CustomerHandoverStrategy customerStrategy,
        String reason) {

    public UserOffboardingHandoverRequest {
        if (fromUserId <= 0L) {
            throw new InvalidParameterException("fromUserId 必须大于 0");
        }
        if (targetUserId <= 0L) {
            throw new InvalidParameterException("targetUserId 必须大于 0");
        }
        if (customerStrategy == null) {
            customerStrategy = CustomerHandoverStrategy.TRANSFER_TO_USER;
        }
    }
}
