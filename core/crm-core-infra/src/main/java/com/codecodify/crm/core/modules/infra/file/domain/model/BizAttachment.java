package com.codecodify.crm.core.modules.infra.file.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 业务单据附件关联领域模型。
 */
public record BizAttachment(
        Long id,
        String bizType,
        long bizId,
        long fileId,
        String category,
        String remark,
        long creator,
        Instant createTime) {

    private static final int MAX_CATEGORY_LEN = 64;
    private static final int MAX_REMARK_LEN = 255;

    public BizAttachment {
        bizType = FilePolicy.normalizeBizType(bizType);
        if (bizId <= 0L) {
            throw new InvalidParameterException("bizId 必须大于 0");
        }
        if (fileId <= 0L) {
            throw new InvalidParameterException("fileId 必须大于 0");
        }
        category = normalizeOptional(category, MAX_CATEGORY_LEN, "category");
        remark = normalizeOptional(remark, MAX_REMARK_LEN, "remark");
    }

    public static BizAttachment create(
            String bizType,
            long bizId,
            long fileId,
            String category,
            String remark,
            long creator,
            Instant now) {
        return new BizAttachment(null, bizType, bizId, fileId, category, remark, creator, now);
    }

    private static String normalizeOptional(String raw, int maxLen, String field) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(field + " 长度不能超过 " + maxLen + " 个字符");
        }
        return trimmed;
    }
}
