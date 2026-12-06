package com.codecodify.crm.core.modules.infra.file.application.dto;

import java.time.Instant;

/**
 * 已存储文件元数据只读视图。
 */
public record FileObjectView(
        long id,
        String storageType,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        String sha256,
        String bizType,
        Long bizId,
        long creator,
        Instant createTime) {
}
