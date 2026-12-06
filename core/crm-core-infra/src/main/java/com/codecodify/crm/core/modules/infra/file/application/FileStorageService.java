package com.codecodify.crm.core.modules.infra.file.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.file.application.dto.BizAttachmentView;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileDownloadView;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileObjectView;
import com.codecodify.crm.core.modules.infra.file.application.port.BizAttachmentQueryPort;
import com.codecodify.crm.core.modules.infra.file.application.port.FileBinaryStoragePort;
import com.codecodify.crm.core.modules.infra.file.domain.model.BizAttachment;
import com.codecodify.crm.core.modules.infra.file.domain.model.FileObject;
import com.codecodify.crm.core.modules.infra.file.domain.model.FilePolicy;
import com.codecodify.crm.core.modules.infra.file.domain.repository.BizAttachmentRepository;
import com.codecodify.crm.core.modules.infra.file.domain.repository.FileObjectRepository;
import com.codecodify.crm.core.modules.infra.support.audit.InfraAuditOperatorResolver;
import com.codecodify.crm.core.modules.infra.support.transaction.InfraWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 本地文件上传、下载与业务单据附件应用服务：
 * 执行扩展名与文件头格式校验、防路径穿越存储、按所属业务单据数据权限控制读写下载，并在无引用时清理本地文件。
 */
@Service
public class FileStorageService {

    private static final String PERM_COMPANY_UPDATE = "system:company:update";
    private static final long MIN_CONFIGURED_BYTES = 1_024L;
    private static final long MAX_CONFIGURED_BYTES = 25L * 1024L * 1024L;
    private static final DateTimeFormatter YEAR_MONTH_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy/MM").withZone(ZoneOffset.UTC);

    private final FileObjectRepository fileRepository;
    private final BizAttachmentRepository attachmentRepository;
    private final FileBinaryStoragePort binaryStorage;
    private final BizAttachmentQueryPort attachmentQueries;
    private final BizAttachmentAccessRegistry accessRegistry;
    private final CurrentUserAccessor currentUserAccessor;
    private final PermissionChecker permissionChecker;
    private final UserApi userApi;
    private final InfraAuditOperatorResolver operatorResolver;
    private final InfraWriteTransactions writeTransactions;
    private final Clock clock;
    private final long maxSizeBytes;

    public FileStorageService(
            FileObjectRepository fileRepository,
            BizAttachmentRepository attachmentRepository,
            FileBinaryStoragePort binaryStorage,
            BizAttachmentQueryPort attachmentQueries,
            BizAttachmentAccessRegistry accessRegistry,
            CurrentUserAccessor currentUserAccessor,
            PermissionChecker permissionChecker,
            UserApi userApi,
            InfraAuditOperatorResolver operatorResolver,
            InfraWriteTransactions writeTransactions,
            Clock clock,
            @Value("${crm.infra.file.max-size-bytes:10485760}") long configuredMaxSizeBytes) {
        this.fileRepository = fileRepository;
        this.attachmentRepository = attachmentRepository;
        this.binaryStorage = binaryStorage;
        this.attachmentQueries = attachmentQueries;
        this.accessRegistry = accessRegistry;
        this.currentUserAccessor = currentUserAccessor;
        this.permissionChecker = permissionChecker;
        this.userApi = userApi;
        this.operatorResolver = operatorResolver;
        this.writeTransactions = writeTransactions;
        this.clock = clock;
        this.maxSizeBytes = Math.clamp(configuredMaxSizeBytes, MIN_CONFIGURED_BYTES, MAX_CONFIGURED_BYTES);
    }

    public FileObjectView uploadFile(
            String originalFilename,
            long declaredSizeBytes,
            InputStream contentStream,
            String bizType,
            Long bizId) {
        String normalizedBizType = FilePolicy.normalizeOptionalBizType(bizType);
        if (normalizedBizType != null) {
            if (bizId == null || bizId <= 0L) {
                throw new InvalidParameterException("指定 bizType 时 bizId 必须大于 0");
            }
            accessRegistry.checkWrite(normalizedBizType, bizId);
        } else {
            requireAuthenticatedUser();
        }
        return storeFileAndRun(
                originalFilename,
                declaredSizeBytes,
                contentStream,
                normalizedBizType,
                bizId,
                (fileId, file, now) -> toFileView(fileId, file, now));
    }

    public BizAttachmentView uploadAttachment(
            String bizType,
            long bizId,
            String category,
            String remark,
            String originalFilename,
            long declaredSizeBytes,
            InputStream contentStream) {
        String normalizedBizType = FilePolicy.normalizeBizType(bizType);
        accessRegistry.checkWrite(normalizedBizType, bizId);
        long operator = operatorResolver.resolve();
        BizAttachmentView view = storeFileAndRun(
                originalFilename,
                declaredSizeBytes,
                contentStream,
                normalizedBizType,
                bizId,
                (fileId, file, now) -> {
                    BizAttachment attachment = BizAttachment.create(
                            normalizedBizType, bizId, fileId, category, remark, operator, now);
                    long attachmentId = attachmentRepository.createAttachment(attachment, operator, now);
                    return new BizAttachmentView(
                            attachmentId,
                            attachment.bizType(),
                            attachment.bizId(),
                            fileId,
                            file.originalName(),
                            file.extension(),
                            file.contentType(),
                            file.sizeBytes(),
                            attachment.category(),
                            attachment.remark(),
                            operator,
                            null,
                            now);
                });
        return enrichCreatorNames(List.of(view)).getFirst();
    }

    @Transactional(readOnly = true)
    public List<BizAttachmentView> listAttachments(String bizType, long bizId) {
        String normalizedBizType = FilePolicy.normalizeBizType(bizType);
        accessRegistry.checkRead(normalizedBizType, bizId);
        return enrichCreatorNames(attachmentQueries.listByBiz(normalizedBizType, bizId));
    }

    @Transactional(readOnly = true)
    public FileDownloadView prepareDownload(long fileId) {
        if (fileId <= 0L) {
            throw new InvalidParameterException("fileId 必须大于 0");
        }
        FileObject file = fileRepository.findById(fileId)
                .orElseThrow(() -> new BusinessException(InfraErrorCodes.FILE_NOT_FOUND));
        authorizeFileRead(file);
        Path diskPath = binaryStorage.resolveExisting(file.relativePath());
        return new FileDownloadView(
                file.persistedId(),
                file.originalName(),
                file.extension(),
                file.contentType(),
                file.sizeBytes(),
                FilePolicy.isInlineSafe(file.extension()),
                diskPath);
    }

    @Transactional(readOnly = true)
    public Optional<FileObjectView> getFile(long fileId) {
        if (fileId <= 0L) {
            throw new InvalidParameterException("fileId 必须大于 0");
        }
        return fileRepository.findById(fileId)
                .map(file -> toFileView(file.persistedId(), file, file.createTime()));
    }

    @Transactional(readOnly = true)
    public boolean exists(long fileId) {
        return fileId > 0L && fileRepository.findById(fileId).isPresent();
    }

    public void deleteAttachment(long attachmentId) {
        if (attachmentId <= 0L) {
            throw new InvalidParameterException("attachmentId 必须大于 0");
        }
        String relativePathToDelete = writeTransactions.required(() -> {
            BizAttachment attachment = attachmentRepository.lockAttachmentById(attachmentId)
                    .orElseThrow(() -> new BusinessException(InfraErrorCodes.ATTACHMENT_NOT_FOUND));
            accessRegistry.checkWrite(attachment.bizType(), attachment.bizId());
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            if (!attachmentRepository.logicalDeleteAttachment(attachmentId, operator, now)) {
                throw new BusinessException(InfraErrorCodes.ATTACHMENT_NOT_FOUND);
            }
            if (attachmentRepository.countActiveAttachmentsByFileId(attachment.fileId()) == 0L) {
                Optional<FileObject> fileOpt = fileRepository.lockById(attachment.fileId());
                if (fileOpt.isPresent()) {
                    fileRepository.logicalDelete(attachment.fileId(), operator, now);
                    return fileOpt.get().relativePath();
                }
            }
            return null;
        });
        if (relativePathToDelete != null) {
            binaryStorage.deleteQuietly(relativePathToDelete);
        }
    }

    public void deleteFile(long fileId) {
        if (fileId <= 0L) {
            throw new InvalidParameterException("fileId 必须大于 0");
        }
        String relativePathToDelete = writeTransactions.required(() -> {
            FileObject file = fileRepository.lockById(fileId)
                    .orElseThrow(() -> new BusinessException(InfraErrorCodes.FILE_NOT_FOUND));
            authorizeFileWrite(file);
            long operator = operatorResolver.resolve();
            Instant now = clock.instant();
            if (!fileRepository.logicalDelete(fileId, operator, now)) {
                throw new BusinessException(InfraErrorCodes.FILE_NOT_FOUND);
            }
            return attachmentRepository.countActiveAttachmentsByFileId(fileId) == 0L ? file.relativePath() : null;
        });
        if (relativePathToDelete != null) {
            binaryStorage.deleteQuietly(relativePathToDelete);
        }
    }

    private <T> T storeFileAndRun(
            String originalFilename,
            long declaredSizeBytes,
            InputStream contentStream,
            String bizType,
            Long bizId,
            PersistedFileCallback<T> callback) {
        if (contentStream == null) {
            throw new BusinessException(InfraErrorCodes.FILE_EMPTY);
        }
        boolean imageOnly = FilePolicy.COMPANY_LOGO_BIZ_TYPE.equals(bizType);
        long effectiveLimit = imageOnly ? Math.min(maxSizeBytes, FilePolicy.MAX_COMPANY_LOGO_BYTES) : maxSizeBytes;
        if (declaredSizeBytes > effectiveLimit) {
            throw new BusinessException(InfraErrorCodes.FILE_TOO_LARGE);
        }

        String sanitizedName = FilePolicy.sanitizeFilename(originalFilename);
        String extension = FilePolicy.extractAndValidateExtension(sanitizedName, imageOnly);
        byte[] bytes = readBoundedBytes(contentStream, effectiveLimit);
        FilePolicy.validateMagicBytes(extension, bytes);
        String contentType = FilePolicy.safeContentType(extension);
        String sha256 = sha256Hex(bytes);

        Instant now = clock.instant();
        String relativePath = YEAR_MONTH_FORMATTER.format(now) + "/" + UUID.randomUUID() + "." + extension;
        binaryStorage.write(relativePath, bytes);
        try {
            long operator = operatorResolver.resolve();
            FileObject fileObject = FileObject.createLocal(
                    relativePath,
                    sanitizedName,
                    extension,
                    contentType,
                    bytes.length,
                    sha256,
                    bizType,
                    bizId,
                    operator,
                    now);
            return writeTransactions.required(() -> {
                long fileId = fileRepository.create(fileObject, operator, now);
                return callback.afterFileCreated(fileId, fileObject, now);
            });
        } catch (RuntimeException ex) {
            binaryStorage.deleteQuietly(relativePath);
            throw ex;
        }
    }

    private void authorizeFileRead(FileObject file) {
        List<BizAttachment> links = attachmentRepository.findAttachmentsByFileId(file.persistedId());
        if (!links.isEmpty()) {
            for (BizAttachment link : links) {
                try {
                    accessRegistry.checkRead(link.bizType(), link.bizId());
                    return;
                } catch (AccessDeniedException | BusinessException _) {
                    // 尝试检查该文件关联的下一条业务单据权限
                }
            }
            throw new AccessDeniedException("无权下载该业务附件关联的文件");
        }
        if (file.bizType() != null && file.bizId() != null) {
            accessRegistry.checkRead(file.bizType(), file.bizId());
            return;
        }
        LoginUser user = requireAuthenticatedUser();
        if (user.id() == file.creator() || permissionChecker.hasPermission(PERM_COMPANY_UPDATE)) {
            return;
        }
        throw new AccessDeniedException("无权下载该文件");
    }

    private void authorizeFileWrite(FileObject file) {
        List<BizAttachment> links = attachmentRepository.findAttachmentsByFileId(file.persistedId());
        if (!links.isEmpty()) {
            for (BizAttachment link : links) {
                accessRegistry.checkWrite(link.bizType(), link.bizId());
            }
            return;
        }
        if (file.bizType() != null && file.bizId() != null) {
            accessRegistry.checkWrite(file.bizType(), file.bizId());
            return;
        }
        LoginUser user = requireAuthenticatedUser();
        if (user.id() == file.creator() || permissionChecker.hasPermission(PERM_COMPANY_UPDATE)) {
            return;
        }
        throw new AccessDeniedException("无权删除该文件");
    }

    private LoginUser requireAuthenticatedUser() {
        return currentUserAccessor.getCurrentUser()
                .filter(user -> !user.passwordChangeRequired())
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    private List<BizAttachmentView> enrichCreatorNames(List<BizAttachmentView> items) {
        if (items.isEmpty()) {
            return List.of();
        }
        Set<Long> creatorIds = items.stream()
                .map(BizAttachmentView::creator)
                .filter(id -> id > 0L)
                .collect(Collectors.toSet());
        if (creatorIds.isEmpty()) {
            return items;
        }
        Map<Long, String> namesById = userApi.getUsers(creatorIds).stream()
                .collect(Collectors.toMap(UserDto::id, UserDto::nickname, (a, _) -> a));
        return items.stream()
                .map(item -> item.withCreatorName(namesById.get(item.creator())))
                .toList();
    }

    private static byte[] readBoundedBytes(InputStream stream, long limitBytes) {
        int maxPlusOne = Math.toIntExact(limitBytes + 1L);
        byte[] bytes;
        try {
            bytes = stream.readNBytes(maxPlusOne);
        } catch (IOException ex) {
            throw new BusinessException(InfraErrorCodes.FILE_STORAGE_ERROR);
        }
        if (bytes.length == 0) {
            throw new BusinessException(InfraErrorCodes.FILE_EMPTY);
        }
        if (bytes.length > limitBytes) {
            throw new BusinessException(InfraErrorCodes.FILE_TOO_LARGE);
        }
        return bytes;
    }

    private static String sha256Hex(byte[] bytes) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(bytes);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("初始化 SHA-256 摘要器失败", ex);
        }
    }

    private static FileObjectView toFileView(long fileId, FileObject file, Instant createTime) {
        return new FileObjectView(
                fileId,
                file.storageType(),
                file.originalName(),
                file.extension(),
                file.contentType(),
                file.sizeBytes(),
                file.sha256(),
                file.bizType(),
                file.bizId(),
                file.creator(),
                createTime);
    }

    @FunctionalInterface
    private interface PersistedFileCallback<T> {
        T afterFileCreated(long fileId, FileObject file, Instant now);
    }
}
