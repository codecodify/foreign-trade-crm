package com.codecodify.crm.core.modules.infra.file.application.dto;

import java.nio.file.Path;

/**
 * 文件下载准备结果视图。
 */
public record FileDownloadView(
        long id,
        String originalName,
        String extension,
        String contentType,
        long sizeBytes,
        boolean inlineSafe,
        Path diskPath) {
}
