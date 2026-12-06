package com.codecodify.crm.core.modules.system.handover.application.dto;

import java.util.Objects;

/**
 * 单个业务模块的待交接记录统计条目。
 */
public record UserHandoverAssetCountView(
        String bizType,
        String displayName,
        long pendingCount) {

    public UserHandoverAssetCountView {
        Objects.requireNonNull(bizType, "bizType 不能为空");
        Objects.requireNonNull(displayName, "displayName 不能为空");
    }
}
