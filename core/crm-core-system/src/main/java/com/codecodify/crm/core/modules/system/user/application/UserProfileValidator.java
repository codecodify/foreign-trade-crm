package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import jakarta.validation.Validator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Component;

import java.util.Comparator;

/** 创建与局部更新共用的资料校验，HTTP 入口和内部直接调用遵守同一约束。 */
@Component
public final class UserProfileValidator {

    private final Validator validator;

    public UserProfileValidator(Validator validator) {
        this.validator = validator;
    }

    /** 字段均可空；更新时未提供的字段按 null 跳过校验，不读取或覆盖原值。 */
    void validate(String email, String mobile, String remark) {
        validator.validate(new Profile(email, mobile, remark)).stream()
                .min(Comparator.comparing(violation -> violation.getPropertyPath().toString()))
                .ifPresent(violation -> {
                    throw new InvalidParameterException(violation.getPropertyPath() + " " + violation.getMessage());
                });
    }

    /** 仅属应用内部校验数据，不作为 DTO 或领域对象对外传递。 */
    private record Profile(@Email @Size(max = 128) String email,
                           @Size(max = 32) String mobile,
                           @Size(max = 500) String remark) {
    }
}
