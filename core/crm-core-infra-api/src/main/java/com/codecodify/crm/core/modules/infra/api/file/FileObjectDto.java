package com.codecodify.crm.core.modules.infra.api.file;

import java.time.Instant;

/**
 * 已存储文件元数据跨模块只读 DTO。
 */
public record FileObjectDto(
        long id,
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
