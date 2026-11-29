package com.codecodify.crm.core.modules.inquiry.api.dto;

import java.util.Objects;

/**
 * 询盘分级输出结论（分级结果仅作为建议，业务员可人工修改）。
 */
public record InquiryClassificationResult(
        InquiryGrade grade,
        String reason) {

    public InquiryClassificationResult {
        Objects.requireNonNull(grade, "grade 不能为空");
        reason = (reason == null || reason.isBlank()) ? null : reason.trim();
    }
}
