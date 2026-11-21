package com.codecodify.crm.core.modules.customer.profile.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.CustomerErrorCodes;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Comparator;

/**
 * 客户与联系人资料共用校验器（包内可见）：校验字段长度、邮箱格式，并拒绝包含 '*' 的脱敏遮罩值回写。
 */
@Component
@RequiredArgsConstructor
final class CustomerProfileValidator {

    private final Validator validator;

    /** 校验客户资料可选字段的长度限制。 */
    void validateCustomer(String name, String website, String countryCode,
                          String source, String tags, String remark) {
        if (name != null && (name.isBlank() || name.trim().length() > 128)) {
            throw new InvalidParameterException("name 长度需在 1..128 之间");
        }
        validateBean(new CustomerProfile(
                trimToNull(website),
                trimToNull(countryCode),
                trimToNull(source),
                trimToNull(tags),
                remark));
    }

    /**
     * 校验联系人资料：拒绝 email、mobile、whatsapp 中包含 '*' 的脱敏占位符回写，
     * 并校验邮箱格式与各字段长度。
     */
    void validateContact(String name, String title, String email,
                         String mobile, String whatsapp, String remark) {
        if ((email != null && email.contains("*"))
                || (mobile != null && mobile.contains("*"))
                || (whatsapp != null && whatsapp.contains("*"))) {
            throw new BusinessException(CustomerErrorCodes.CONTACT_MASKED_VALUE_REJECTED);
        }
        if (name != null && (name.isBlank() || name.trim().length() > 64)) {
            throw new InvalidParameterException("联系人 name 长度需在 1..64 之间");
        }
        validateBean(new ContactProfile(
                trimToNull(title),
                trimToNull(email),
                trimToNull(mobile),
                trimToNull(whatsapp),
                remark));
    }

    private void validateBean(Object target) {
        validator.validate(target).stream()
                .min(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .ifPresent(violation -> {
                    throw new InvalidParameterException(violation.getPropertyPath() + " " + violation.getMessage());
                });
    }

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record CustomerProfile(
            @Size(max = 255) String website,
            @Size(max = 16) String countryCode,
            @Size(max = 64) String source,
            @Size(max = 500) String tags,
            @Size(max = 1000) String remark) {
    }

    private record ContactProfile(
            @Size(max = 64) String title,
            @Email @Size(max = 128) String email,
            @Size(max = 32) String mobile,
            @Size(max = 32) String whatsapp,
            @Size(max = 500) String remark) {
    }
}
