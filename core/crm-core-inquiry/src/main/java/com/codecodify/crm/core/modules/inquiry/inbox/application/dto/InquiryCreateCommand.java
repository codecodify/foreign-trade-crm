package com.codecodify.crm.core.modules.inquiry.inbox.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 接收或录入外贸询盘命令。
 */
public record InquiryCreateCommand(
        String source,
        String subject,
        String content,
        String companyName,
        String contactName,
        String email,
        String mobile,
        String whatsapp,
        String website,
        String countryCode,
        Long productId,
        Long productCategoryId,
        Integer expectedQuantity,
        Long ownerUserId) {

    public InquiryCreateCommand {
        if (subject == null || subject.isBlank()) {
            throw new InvalidParameterException("subject 不能为空");
        }
        if (content == null || content.isBlank()) {
            throw new InvalidParameterException("content 不能为空");
        }
        if (productId != null && productId <= 0L) {
            throw new InvalidParameterException("productId 必须大于 0");
        }
        if (productCategoryId != null && productCategoryId <= 0L) {
            throw new InvalidParameterException("productCategoryId 必须大于 0");
        }
        if (expectedQuantity != null && expectedQuantity < 1) {
            throw new InvalidParameterException("expectedQuantity 必须大于等于 1");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }
}
