package com.codecodify.crm.core.modules.system.handover.adapter.web.response;

import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverAssetCountView;
import com.codecodify.crm.core.modules.system.handover.application.dto.UserHandoverPreviewView;

import java.util.List;

/**
 * 员工离职交接记录统计预览响应。
 */
public record UserHandoverPreviewResponse(
        String fromUserId,
        String fromNickname,
        int userStatus,
        long totalPendingCount,
        List<AssetCountItem> items) {

    public static UserHandoverPreviewResponse from(UserHandoverPreviewView view) {
        return new UserHandoverPreviewResponse(
                Long.toString(view.fromUserId()),
                view.fromNickname(),
                view.userStatus(),
                view.totalPendingCount(),
                view.items().stream().map(AssetCountItem::from).toList());
    }

    /** 单个业务模块的待交接条数。 */
    public record AssetCountItem(String bizType, String displayName, long pendingCount) {
        static AssetCountItem from(UserHandoverAssetCountView item) {
            return new AssetCountItem(item.bizType(), item.displayName(), item.pendingCount());
        }
    }
}
