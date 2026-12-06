package com.codecodify.crm.core.modules.infra.file.domain.repository;

import com.codecodify.crm.core.modules.infra.file.domain.model.BizAttachment;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 业务附件关联领域仓储接口。
 */
public interface BizAttachmentRepository {

    long createAttachment(BizAttachment attachment, long operator, Instant now);

    Optional<BizAttachment> lockAttachmentById(long id);

    List<BizAttachment> findAttachmentsByFileId(long fileId);

    boolean logicalDeleteAttachment(long id, long operator, Instant now);

    long countActiveAttachmentsByFileId(long fileId);
}
