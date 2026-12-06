package com.codecodify.crm.core.modules.infra.file.adapter.api;

import com.codecodify.crm.core.modules.infra.api.file.FileObjectDto;
import com.codecodify.crm.core.modules.infra.api.file.FileStorageApi;
import com.codecodify.crm.core.modules.infra.file.application.FileStorageService;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileObjectView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * Infra 文件存储对外公开 Java 接口实现。
 */
@Service
@RequiredArgsConstructor
public class FileStorageApiImpl implements FileStorageApi {

    private final FileStorageService fileStorageService;

    @Override
    public Optional<FileObjectDto> getFile(long fileId) {
        return fileStorageService.getFile(fileId).map(FileStorageApiImpl::toDto);
    }

    @Override
    public boolean exists(long fileId) {
        return fileStorageService.exists(fileId);
    }

    @Override
    public void deleteFile(long fileId) {
        fileStorageService.deleteFile(fileId);
    }

    private static FileObjectDto toDto(FileObjectView view) {
        return new FileObjectDto(
                view.id(),
                view.originalName(),
                view.extension(),
                view.contentType(),
                view.sizeBytes(),
                view.sha256(),
                view.bizType(),
                view.bizId(),
                view.creator(),
                view.createTime());
    }
}
