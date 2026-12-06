package com.codecodify.crm.core.modules.system.handover.adapter.web.response;

import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverResultView;

import java.util.List;

/**
 * 员工离职一键交接结果响应。
 */
public record UserHandoverResultResponse(
        String fromUserId,
        String targetUserId,
        boolean sourceUserDisabled,
        long totalTransferredCount,
        List<TransferredItem> items) {

    public static UserHandoverResultResponse from(UserHandoverResultView view) {
        return new UserHandoverResultResponse(
                Long.toString(view.fromUserId()),
                Long.toString(view.targetUserId()),
                view.sourceUserDisabled(),
                view.totalTransferredCount(),
                view.items().stream().map(TransferredItem::from).toList());
    }

    /** 单个业务模块的已移交条数。 */
    public record TransferredItem(String bizType, String displayName, long transferredCount) {
        static TransferredItem from(UserHandoverResultView.TransferredAssetItem item) {
            return new TransferredItem(item.bizType(), item.displayName(), item.transferredCount());
        }
    }
}
