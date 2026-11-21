package com.codecodify.crm.core.modules.system.user.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 用户资料校验测试：验证邮箱与手机号禁止回写含 '*' 的脱敏占位串，同时不误伤备注字段。 */
class UserProfileValidatorTest {

    private static ValidatorFactory factory;
    private static Validator validator;
    private static UserProfileValidator profileValidator;

    @BeforeAll
    static void init() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
        profileValidator = new UserProfileValidator(validator);
    }

    @AfterAll
    static void close() {
        factory.close();
    }

    @Test
    void rejectsMaskedEmailAndMobileEvenIfEmailFormatLooksValid() {
        assertThatThrownBy(() -> profileValidator.validate("c***@abc.com", null, null))
                .isInstanceOf(InvalidParameterException.class);
        assertThatThrownBy(() -> profileValidator.validate(null, "138****5678", null))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void allowsNormalValuesNullAndAsterisksInRemark() {
        assertThatNoException().isThrownBy(() -> {
            profileValidator.validate(null, null, null);
            profileValidator.validate("alice@example.com", "13812345678", "VIP***客户备注");
        });
    }
}
