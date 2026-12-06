package com.codecodify.crm.core.modules.system.handover.application.dto;

import java.util.List;
import java.util.Objects;

/**
 * 员工离职一键交接执行结果视图。
 */
public record UserHandoverResultView(
        long fromUserId,
        long targetUserId,
        boolean sourceUserDisabled,
        long totalTransferredCount,
        List<TransferredAssetItem> items) {

    public UserHandoverResultView {
        Objects.requireNonNull(items, "items 不能为空");
        items = List.copyOf(items);
    }

    /** 单个业务模块的已移交资产统计。 */
    public record TransferredAssetItem(String bizType, String displayName, long transferredCount) {
    }
}
