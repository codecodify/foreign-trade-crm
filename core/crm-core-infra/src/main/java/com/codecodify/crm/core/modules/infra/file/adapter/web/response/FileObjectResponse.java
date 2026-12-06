package com.codecodify.crm.core.modules.infra.file.adapter.web.response;

import com.codecodify.crm.core.modules.infra.file.application.dto.FileObjectView;

import java.time.Instant;

/**
 * 上传文件结果 HTTP 响应 DTO。
 */
public record FileObjectResponse(
        String id,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        String sha256,
        String bizType,
        String bizId,
        Instant createTime) {

    public static FileObjectResponse from(FileObjectView view) {
        return new FileObjectResponse(
                Long.toString(view.id()),
                view.originalName(),
                view.extension(),
                view.contentType(),
                view.sizeBytes(),
                view.sha256(),
                view.bizType(),
                view.bizId() == null ? null : Long.toString(view.bizId()),
                view.createTime());
    }
}
