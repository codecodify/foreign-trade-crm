package com.codecodify.crm.core.modules.infra.file.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.api.file.BizAttachmentAccessChecker;
import com.codecodify.crm.core.modules.infra.file.application.dto.BizAttachmentView;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileDownloadView;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileObjectView;
import com.codecodify.crm.core.modules.infra.file.application.port.BizAttachmentQueryPort;
import com.codecodify.crm.core.modules.infra.file.domain.model.BizAttachment;
import com.codecodify.crm.core.modules.infra.file.domain.model.FileObject;
import com.codecodify.crm.core.modules.infra.file.domain.repository.BizAttachmentRepository;
import com.codecodify.crm.core.modules.infra.file.domain.repository.FileObjectRepository;
import com.codecodify.crm.core.modules.infra.file.infrastructure.storage.LocalFileStorageAdapter;
import com.codecodify.crm.core.modules.infra.support.audit.InfraAuditOperatorResolver;
import com.codecodify.crm.core.modules.infra.support.transaction.InfraWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.user.UserApi;
import com.codecodify.crm.core.modules.system.api.user.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link FileStorageService} 与 {@link LocalFileStorageAdapter} 本地存储、文件头格式校验、路径安全与防越权下载单元测试。
 */
class FileStorageServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-06T10:00:00Z");
    private static final byte[] SAMPLE_PDF = "%PDF-1.7\n1 0 obj\n<<>>\nendobj\n".getBytes(StandardCharsets.UTF_8);
    private static final byte[] SAMPLE_PNG = new byte[]{
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x00, 0x00, 0x0D
    };

    @TempDir
    Path tempDir;

    private final FileObjectRepository fileRepository = mock(FileObjectRepository.class);
    private final BizAttachmentRepository attachmentRepository = mock(BizAttachmentRepository.class);
    private final BizAttachmentQueryPort attachmentQueries = mock(BizAttachmentQueryPort.class);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final UserApi userApi = mock(UserApi.class);
    private final BizAttachmentAccessChecker customerChecker = mock(BizAttachmentAccessChecker.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private LocalFileStorageAdapter localStorage;
    private FileStorageService fileStorageService;

    @BeforeEach
    void setUp() {
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new InfraWriteTransactions(tm);
        InfraAuditOperatorResolver operatorResolver = () -> 9L;

        when(currentUserAccessor.getCurrentUser()).thenReturn(
                Optional.of(new LoginUser(9L, 100L, Set.of("SALES"), Set.of(), false)));
        when(customerChecker.bizType()).thenReturn("customer");

        var logoChecker = new CompanyLogoAttachmentAccessChecker(currentUserAccessor, permissionChecker);
        var registry = new BizAttachmentAccessRegistry(List.of(logoChecker, customerChecker));

        localStorage = new LocalFileStorageAdapter(tempDir.toString());
        fileStorageService = new FileStorageService(
                fileRepository,
                attachmentRepository,
                localStorage,
                attachmentQueries,
                registry,
                currentUserAccessor,
                permissionChecker,
                userApi,
                operatorResolver,
                writeTransactions,
                clock,
                10L * 1024L * 1024L);
    }

    @Test
    void validPdfUploadWritesUnderYearMonthAndPreparesAttachmentDownload() {
        when(fileRepository.create(any(), eq(9L), eq(NOW))).thenReturn(101L);

        FileObjectView view = fileStorageService.uploadFile(
                "../../Proforma Invoice.pdf", SAMPLE_PDF.length, new ByteArrayInputStream(SAMPLE_PDF), null, null);

        assertThat(view.id()).isEqualTo(101L);
        assertThat(view.originalName()).isEqualTo("Proforma Invoice.pdf");
        assertThat(view.extension()).isEqualTo("pdf");
        assertThat(view.contentType()).isEqualTo("application/pdf");

        ArgumentCaptor<FileObject> fileCaptor = ArgumentCaptor.forClass(FileObject.class);
        verify(fileRepository).create(fileCaptor.capture(), eq(9L), eq(NOW));
        String relativePath = fileCaptor.getValue().relativePath();
        assertThat(relativePath).startsWith("2026/12/").endsWith(".pdf");
        assertThat(Files.exists(tempDir.resolve(relativePath))).isTrue();

        FileObject persisted = new FileObject(
                101L, "LOCAL", relativePath, view.originalName(), view.extension(),
                view.contentType(), view.sizeBytes(), view.sha256(), null, null, 9L, NOW);
        when(fileRepository.findById(101L)).thenReturn(Optional.of(persisted));
        when(attachmentRepository.findAttachmentsByFileId(101L)).thenReturn(List.of());

        FileDownloadView download = fileStorageService.prepareDownload(101L);
        assertThat(download.inlineSafe()).isFalse();
        assertThat(download.contentType()).isEqualTo("application/pdf");
        assertThat(download.diskPath()).isEqualTo(tempDir.resolve(relativePath).normalize());
    }

    @Test
    void spoofedPdfHeaderIsRejected() {
        byte[] fakePdf = "<html><script>alert(1)</script></html>".getBytes(StandardCharsets.UTF_8);

        assertThatThrownBy(() -> fileStorageService.uploadFile(
                "evil.pdf", fakePdf.length, new ByteArrayInputStream(fakePdf), null, null))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED));
    }

    @Test
    void companyLogoRequiresPermissionAndOnlyAcceptsImages() {
        when(permissionChecker.hasPermission("system:company:update")).thenReturn(true);

        assertThatThrownBy(() -> fileStorageService.uploadFile(
                "not-an-image.pdf", SAMPLE_PDF.length, new ByteArrayInputStream(SAMPLE_PDF), "company_logo", 1L))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getErrorCode())
                        .isEqualTo(InfraErrorCodes.FILE_TYPE_NOT_ALLOWED));

        when(fileRepository.create(any(), eq(9L), eq(NOW))).thenReturn(202L);
        FileObjectView logoView = fileStorageService.uploadFile(
                "logo.png", SAMPLE_PNG.length, new ByteArrayInputStream(SAMPLE_PNG), "company_logo", 1L);
        assertThat(logoView.extension()).isEqualTo("png");

        ArgumentCaptor<FileObject> captor = ArgumentCaptor.forClass(FileObject.class);
        verify(fileRepository).create(captor.capture(), eq(9L), eq(NOW));
        FileObject stored = new FileObject(
                202L, "LOCAL", captor.getValue().relativePath(), "logo.png", "png",
                "image/png", SAMPLE_PNG.length, logoView.sha256(), "company_logo", 1L, 9L, NOW);
        when(fileRepository.findById(202L)).thenReturn(Optional.of(stored));
        when(attachmentRepository.findAttachmentsByFileId(202L)).thenReturn(List.of());

        FileDownloadView logoDownload = fileStorageService.prepareDownload(202L);
        assertThat(logoDownload.inlineSafe()).isTrue();
    }

    @Test
    void localStorageRejectsPathTraversalAttempts() {
        assertThatThrownBy(() -> localStorage.write("../escape.pdf", SAMPLE_PDF))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> localStorage.resolveExisting("2026/../../etc/passwd"))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> localStorage.resolveExisting("/abs/path.pdf"))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void downloadBlockedWhenBizAttachmentAccessCheckerDeniesRead() {
        localStorage.write("2026/12/secret.pdf", SAMPLE_PDF);
        var stored = new FileObject(
                301L, "LOCAL", "2026/12/secret.pdf", "secret.pdf", "pdf",
                "application/pdf", SAMPLE_PDF.length, "abc", "customer", 888L, 99L, NOW);
        when(fileRepository.findById(301L)).thenReturn(Optional.of(stored));
        when(attachmentRepository.findAttachmentsByFileId(301L)).thenReturn(List.of(
                new BizAttachment(401L, "customer", 888L, 301L, "合同", null, 99L, NOW)));
        doThrow(new AccessDeniedException("无权访问该客户"))
                .when(customerChecker).checkRead(888L);

        assertThatThrownBy(() -> fileStorageService.prepareDownload(301L))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void attachmentUploadEnrichesCreatorAndDeleteLastReferenceRemovesDiskFile() {
        when(fileRepository.create(any(), eq(9L), eq(NOW))).thenReturn(501L);
        when(attachmentRepository.createAttachment(any(), eq(9L), eq(NOW))).thenReturn(601L);
        when(userApi.getUsers(Set.of(9L))).thenReturn(List.of(
                new UserDto(9L, "alice", "Alice", 100L, null, null, 0)));

        BizAttachmentView uploaded = fileStorageService.uploadAttachment(
                "customer",
                123L,
                "合同/PI",
                "首单合同",
                "contract.pdf",
                SAMPLE_PDF.length,
                new ByteArrayInputStream(SAMPLE_PDF));

        assertThat(uploaded.id()).isEqualTo(601L);
        assertThat(uploaded.fileId()).isEqualTo(501L);
        assertThat(uploaded.creatorName()).isEqualTo("Alice");

        ArgumentCaptor<FileObject> fileCaptor = ArgumentCaptor.forClass(FileObject.class);
        verify(fileRepository).create(fileCaptor.capture(), eq(9L), eq(NOW));
        String relativePath = fileCaptor.getValue().relativePath();
        Path savedPath = tempDir.resolve(relativePath);
        assertThat(Files.exists(savedPath)).isTrue();

        var attachment = new BizAttachment(601L, "customer", 123L, 501L, "合同/PI", "首单合同", 9L, NOW);
        var storedFile = new FileObject(
                501L, "LOCAL", relativePath, "contract.pdf", "pdf", "application/pdf",
                SAMPLE_PDF.length, "hash", "customer", 123L, 9L, NOW);
        when(attachmentRepository.lockAttachmentById(601L)).thenReturn(Optional.of(attachment));
        when(attachmentRepository.logicalDeleteAttachment(eq(601L), eq(9L), eq(NOW))).thenReturn(true);
        when(attachmentRepository.countActiveAttachmentsByFileId(501L)).thenReturn(0L);
        when(fileRepository.lockById(501L)).thenReturn(Optional.of(storedFile));
        when(fileRepository.logicalDelete(eq(501L), eq(9L), eq(NOW))).thenReturn(true);

        fileStorageService.deleteAttachment(601L);

        verify(customerChecker, times(2)).checkWrite(123L);
        verify(fileRepository).logicalDelete(eq(501L), eq(9L), eq(NOW));
        assertThat(Files.exists(savedPath)).isFalse();
    }
}
