package com.codecodify.crm.core.modules.infra.file.infrastructure.storage;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.file.application.port.FileBinaryStoragePort;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.lang.System.Logger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/**
 * 本地磁盘文件存储适配器：严格限制所有读写路径均落在配置的根目录内，阻断路径穿越。
 */
@Component
public class LocalFileStorageAdapter implements FileBinaryStoragePort {

    private static final Logger log = System.getLogger(LocalFileStorageAdapter.class.getName());

    private final Path rootDir;

    public LocalFileStorageAdapter(
            @Value("${crm.infra.file.storage-dir:./data/crm-files}") String storageDir) {
        if (storageDir == null || storageDir.isBlank()) {
            throw new InvalidParameterException("crm.infra.file.storage-dir 不能为空");
        }
        this.rootDir = Path.of(storageDir.trim()).toAbsolutePath().normalize();
    }

    @Override
    public void write(String relativePath, byte[] bytes) {
        Path target = resolveSafePath(relativePath);
        try {
            Path parent = target.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(target, bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException ex) {
            throw new BusinessException(InfraErrorCodes.FILE_STORAGE_ERROR);
        }
    }

    @Override
    public Path resolveExisting(String relativePath) {
        Path target = resolveSafePath(relativePath);
        if (!Files.exists(target) || !Files.isRegularFile(target)) {
            throw new BusinessException(InfraErrorCodes.FILE_NOT_FOUND);
        }
        return target;
    }

    @Override
    public void deleteQuietly(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            return;
        }
        try {
            Path target = resolveSafePath(relativePath);
            Files.deleteIfExists(target);
        } catch (RuntimeException | IOException ex) {
            log.log(Logger.Level.WARNING, "清理无引用本地文件失败：path=" + relativePath, ex);
        }
    }

    Path resolveSafePath(String relativePath) {
        if (relativePath == null || relativePath.isBlank()) {
            throw new InvalidParameterException("relativePath 不能为空");
        }
        String trimmed = relativePath.trim();
        if (trimmed.contains("\\") || trimmed.startsWith("/")) {
            throw new InvalidParameterException("非法文件路径，拒绝访问");
        }
        Path candidate = Path.of(trimmed);
        if (candidate.isAbsolute()) {
            throw new InvalidParameterException("禁止使用绝对路径");
        }
        for (Path segment : candidate) {
            String part = segment.toString();
            if ("..".equals(part) || ".".equals(part) || part.isEmpty()) {
                throw new InvalidParameterException("文件路径包含非法上级目录片段，拒绝访问");
            }
        }
        Path resolved = rootDir.resolve(candidate).normalize();
        if (!resolved.startsWith(rootDir) || resolved.equals(rootDir)) {
            throw new InvalidParameterException("文件路径越界，拒绝访问");
        }
        return resolved;
    }
}
