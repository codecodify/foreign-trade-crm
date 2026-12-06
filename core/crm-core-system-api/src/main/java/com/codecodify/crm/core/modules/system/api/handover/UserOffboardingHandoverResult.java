package com.codecodify.crm.core.modules.system.api.handover;

import java.util.Objects;

/**
 * 单个业务模块的离职交接执行结果统计。
 */
public record UserOffboardingHandoverResult(
        String bizType,
        String displayName,
        long transferredCount) {

    public UserOffboardingHandoverResult {
        Objects.requireNonNull(bizType, "bizType 不能为空");
        Objects.requireNonNull(displayName, "displayName 不能为空");
    }
}
