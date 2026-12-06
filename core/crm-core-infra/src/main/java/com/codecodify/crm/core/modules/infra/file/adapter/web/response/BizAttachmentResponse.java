package com.codecodify.crm.core.modules.infra.file.adapter.web.response;

import com.codecodify.crm.core.modules.infra.file.application.dto.BizAttachmentView;

import java.time.Instant;

/**
 * 业务单据附件列表条目 HTTP 响应 DTO。
 */
public record BizAttachmentResponse(
        String id,
        String bizType,
        String bizId,
        String fileId,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        String category,
        String remark,
        String creator,
        String creatorName,
        Instant createTime) {

    public static BizAttachmentResponse from(BizAttachmentView view) {
        return new BizAttachmentResponse(
                Long.toString(view.id()),
                view.bizType(),
                Long.toString(view.bizId()),
                Long.toString(view.fileId()),
                view.originalName(),
                view.extension(),
                view.contentType(),
                view.sizeBytes(),
                view.category(),
                view.remark(),
                Long.toString(view.creator()),
                view.creatorName(),
                view.createTime());
    }
}
