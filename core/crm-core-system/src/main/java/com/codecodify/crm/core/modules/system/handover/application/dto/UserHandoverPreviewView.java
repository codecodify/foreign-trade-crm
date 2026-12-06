package com.codecodify.crm.core.modules.system.handover.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 员工离职交接记录统计预览视图。
 */
public record UserHandoverPreviewView(
        long fromUserId,
        String fromNickname,
        int userStatus,
        long totalPendingCount,
        List<UserHandoverAssetCountView> items) {

    public UserHandoverPreviewView {
        Objects.requireNonNull(items, "items 不能为空");
        items = List.copyOf(items);
    }
}
