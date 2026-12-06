package com.codecodify.crm.core.modules.infra.file.domain.repository;

import com.codecodify.crm.core.modules.infra.file.domain.model.FileObject;

import java.time.Instant;
import java.util.Optional;

/**
 * 文件元数据领域仓储接口。
 */
public interface FileObjectRepository {

    long create(FileObject fileObject, long operator, Instant now);

    Optional<FileObject> findById(long id);

    Optional<FileObject> lockById(long id);

    boolean logicalDelete(long id, long operator, Instant now);
}
