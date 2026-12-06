package com.codecodify.crm.core.modules.infra.file.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 已存储文件元数据领域模型。
 */
public record FileObject(
        Long id,
        String storageType,
        String relativePath,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        String sha256,
        String bizType,
        Long bizId,
        long creator,
        Instant createTime) {

    public FileObject {
        if (storageType == null || storageType.isBlank()) {
            throw new InvalidParameterException("storageType 不能为空");
        }
        if (relativePath == null || relativePath.isBlank()) {
            throw new InvalidParameterException("relativePath 不能为空");
        }
        if (originalName == null || originalName.isBlank()) {
            throw new InvalidParameterException("originalName 不能为空");
        }
        if (extension == null || extension.isBlank()) {
            throw new InvalidParameterException("extension 不能为空");
        }
        if (contentType == null || contentType.isBlank()) {
            throw new InvalidParameterException("contentType 不能为空");
        }
        if (sizeBytes <= 0L) {
            throw new InvalidParameterException("sizeBytes 必须大于 0");
        }
        if (sha256 == null || sha256.isBlank()) {
            throw new InvalidParameterException("sha256 不能为空");
        }
        bizType = FilePolicy.normalizeOptionalBizType(bizType);
        if (bizType != null && (bizId == null || bizId <= 0L)) {
            throw new InvalidParameterException("指定 bizType 时 bizId 必须大于 0");
        }
    }

    public static FileObject createLocal(
            String relativePath,
            String originalName,
            String extension,
            String contentType,
            long sizeBytes,
            String sha256,
            String bizType,
            Long bizId,
            long creator,
            Instant now) {
        return new FileObject(
                null,
                "LOCAL",
                relativePath,
                originalName,
                extension,
                contentType,
                sizeBytes,
                sha256,
                bizType,
                bizId,
                creator,
                now);
    }

    public long persistedId() {
        if (id == null) {
            throw new IllegalStateException("文件尚未持久化");
        }
        return id;
    }
}
