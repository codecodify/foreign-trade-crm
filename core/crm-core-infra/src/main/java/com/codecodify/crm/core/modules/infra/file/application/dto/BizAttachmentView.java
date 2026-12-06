package com.codecodify.crm.core.modules.infra.file.application.dto;

import java.time.Instant;

/**
 * 业务单据附件列表条目视图。
 */
public record BizAttachmentView(
        long id,
        String bizType,
        long bizId,
        long fileId,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        String category,
        String remark,
        long creator,
        String creatorName,
        Instant createTime) {

    public BizAttachmentView withCreatorName(String resolvedCreatorName) {
        return new BizAttachmentView(
                id,
                bizType,
                bizId,
                fileId,
                originalName,
                extension,
                contentType,
                sizeBytes,
                category,
                remark,
                creator,
                resolvedCreatorName,
                createTime);
    }
}
