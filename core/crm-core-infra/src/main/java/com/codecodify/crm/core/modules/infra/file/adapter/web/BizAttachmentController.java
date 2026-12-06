package com.codecodify.crm.core.modules.infra.file.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.infra.InfraErrorCodes;
import com.codecodify.crm.core.modules.infra.file.adapter.web.response.BizAttachmentResponse;
import com.codecodify.crm.core.modules.infra.file.application.FileStorageService;
import com.codecodify.crm.core.modules.infra.support.web.binding.InfraHttpIds;
import com.codecodify.crm.core.modules.infra.support.web.response.MutationResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * 业务单据附件上传、列表与删除 HTTP 接口（通过 {@code BizAttachmentAccessChecker} 按对应业务单据数据权限控制）。
 */
@RestController
@RequestMapping("/admin-api/infra/attachment")
@RequiredArgsConstructor
public class BizAttachmentController {

    private final FileStorageService fileStorageService;

    @GetMapping("/list")
    public List<BizAttachmentResponse> list(
            @RequestParam("bizType") String bizType,
            @RequestParam("bizId") String bizId) {
        long parsedBizId = InfraHttpIds.parsePositive(bizId, "bizId");
        return fileStorageService.listAttachments(bizType, parsedBizId).stream()
                .map(BizAttachmentResponse::from)
                .toList();
    }

    @PostMapping("/upload")
    public BizAttachmentResponse upload(
            @RequestParam("bizType") String bizType,
            @RequestParam("bizId") String bizId,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "remark", required = false) String remark,
            @RequestParam("file") MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(InfraErrorCodes.FILE_EMPTY);
        }
        long parsedBizId = InfraHttpIds.parsePositive(bizId, "bizId");
        try (InputStream stream = file.getInputStream()) {
            return BizAttachmentResponse.from(fileStorageService.uploadAttachment(
                    bizType,
                    parsedBizId,
                    category,
                    remark,
                    file.getOriginalFilename(),
                    file.getSize(),
                    stream));
        } catch (IOException _) {
            throw new BusinessException(InfraErrorCodes.FILE_STORAGE_ERROR);
        }
    }

    @DeleteMapping("/delete")
    public MutationResponse delete(@RequestParam("id") String id) {
        fileStorageService.deleteAttachment(InfraHttpIds.parsePositive(id, "id"));
        return MutationResponse.OK;
    }
}
