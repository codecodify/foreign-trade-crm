package com.codecodify.crm.core.modules.infra.file.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.file.adapter.web.response.FileObjectResponse;
import com.codecodify.crm.core.modules.infra.file.application.FileStorageService;
import com.codecodify.crm.core.modules.infra.file.application.dto.FileDownloadView;
import com.codecodify.crm.core.modules.infra.support.web.binding.InfraHttpIds;
import com.codecodify.crm.core.modules.infra.support.web.response.MutationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;

/**
 * 本地文件上传、安全下载与删除 HTTP 接口（需登录后结合归属权限访问）。
 */
@RestController
@RequestMapping("/admin-api/infra/file")
@RequiredArgsConstructor
public class FileController {

    private final FileStorageService fileStorageService;

    @PostMapping("/upload")
    public FileObjectResponse upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "bizType", required = false) String bizType,
            @RequestParam(value = "bizId", required = false) String bizId) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(InfraErrorCodes.FILE_EMPTY);
        }
        Long parsedBizId = InfraHttpIds.parseOptionalPositive(bizId, "bizId");
        try (InputStream stream = file.getInputStream()) {
            return FileObjectResponse.from(fileStorageService.uploadFile(
                    file.getOriginalFilename(),
                    file.getSize(),
                    stream,
                    bizType,
                    parsedBizId));
        } catch (IOException _) {
            throw new BusinessException(InfraErrorCodes.FILE_STORAGE_ERROR);
        }
    }

    @GetMapping("/download")
    public ResponseEntity<Resource> download(
            @RequestParam("id") String id,
            @RequestParam(value = "inline", defaultValue = "false") boolean inline) {
        FileDownloadView view = fileStorageService.prepareDownload(InfraHttpIds.parsePositive(id, "id"));
        boolean renderInline = inline && view.inlineSafe();
        ContentDisposition disposition = (renderInline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(view.originalName(), StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(view.contentType()))
                .contentLength(view.sizeBytes())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .cacheControl(CacheControl.maxAge(300, TimeUnit.SECONDS).cachePrivate())
                .body(new FileSystemResource(view.diskPath()));
    }

    @DeleteMapping("/delete")
    public MutationResponse delete(@RequestParam("id") String id) {
        fileStorageService.deleteFile(InfraHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }
}
