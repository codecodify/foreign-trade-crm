package com.codecodify.crm.core.modules.infra.file.infrastructure.persistence;

import com.codecodify.crm.core.modules.infra.file.application.dto.BizAttachmentView;
import com.codecodify.crm.core.modules.infra.file.application.port.BizAttachmentQueryPort;
import com.codecodify.crm.core.modules.infra.file.domain.model.BizAttachment;
import com.codecodify.crm.core.modules.infra.file.domain.model.FileObject;
import com.codecodify.crm.core.modules.infra.file.domain.repository.BizAttachmentRepository;
import com.codecodify.crm.core.modules.infra.file.domain.repository.FileObjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 本地文件元数据与业务附件仓储持久化适配器。
 */
@Repository
@RequiredArgsConstructor
public class FilePersistenceAdapter
        implements FileObjectRepository, BizAttachmentRepository, BizAttachmentQueryPort {

    private final FileObjectMapper fileMapper;
    private final BizAttachmentMapper attachmentMapper;

    @Override
    public long create(FileObject fileObject, long operator, Instant now) {
        var row = FileObjectPO.fromNew(fileObject, operator, now);
        if (fileMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("写入文件元数据失败");
        }
        return row.getId();
    }

    @Override
    public Optional<FileObject> findById(long id) {
        return Optional.ofNullable(fileMapper.selectRawById(id)).map(FileObjectPO::toDomain);
    }

    @Override
    public Optional<FileObject> lockById(long id) {
        return Optional.ofNullable(fileMapper.selectByIdForUpdate(id)).map(FileObjectPO::toDomain);
    }

    @Override
    public boolean logicalDelete(long id, long operator, Instant now) {
        return fileMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) == 1;
    }

    @Override
    public long createAttachment(BizAttachment attachment, long operator, Instant now) {
        var row = BizAttachmentPO.fromNew(attachment, operator, now);
        if (attachmentMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("写入业务附件记录失败");
        }
        return row.getId();
    }

    @Override
    public Optional<BizAttachment> lockAttachmentById(long id) {
        return Optional.ofNullable(attachmentMapper.selectByIdForUpdate(id)).map(BizAttachmentPO::toDomain);
    }

    @Override
    public List<BizAttachment> findAttachmentsByFileId(long fileId) {
        return attachmentMapper.selectByFileId(fileId).stream()
                .map(BizAttachmentPO::toDomain)
                .toList();
    }

    @Override
    public boolean logicalDeleteAttachment(long id, long operator, Instant now) {
        return attachmentMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) == 1;
    }

    @Override
    public long countActiveAttachmentsByFileId(long fileId) {
        return attachmentMapper.countActiveByFileId(fileId);
    }

    @Override
    public List<BizAttachmentView> listByBiz(String bizType, long bizId) {
        return attachmentMapper.selectAttachmentsByBiz(bizType, bizId).stream()
                .map(row -> new BizAttachmentView(
                        row.id(),
                        row.bizType(),
                        row.bizId(),
                        row.fileId(),
                        row.originalName(),
                        row.extension(),
                        row.contentType(),
                        row.sizeBytes(),
                        row.category(),
                        row.remark(),
                        row.creator(),
                        null,
                        row.createTime()))
                .toList();
    }
}
