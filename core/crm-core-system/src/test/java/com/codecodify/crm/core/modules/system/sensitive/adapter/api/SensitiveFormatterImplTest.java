package com.codecodify.crm.core.modules.system.sensitive.adapter.api;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** 敏感字段统一格式化接口测试：模式优先、字段明文权限判断与 null/异常处理。 */
class SensitiveFormatterImplTest {

    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);
    private final SensitiveFormatterImpl formatter = new SensitiveFormatterImpl(permissionChecker);

    @Test
    void alwaysMaskedIgnoresPlainPermissionAndByPermissionChecksPermission() {
        when(permissionChecker.hasPermission("system:user:plain-mobile")).thenReturn(true);
        when(permissionChecker.hasPermission("system:user:plain")).thenReturn(false);

        assertThat(formatter.format(SensitiveType.MOBILE, "13812345678",
                MaskingMode.ALWAYS_MASKED, "system:user:plain-mobile")).isEqualTo("138****5678");
        assertThat(formatter.format(SensitiveType.MOBILE, "13812345678",
                MaskingMode.BY_PERMISSION, "system:user:plain-mobile")).isEqualTo("13812345678");
        assertThat(formatter.format(SensitiveType.EMAIL, "alice@abc.com",
                MaskingMode.BY_PERMISSION, "system:user:plain")).isEqualTo("a***@abc.com");
        assertThat(formatter.format(SensitiveType.EMAIL, null,
                MaskingMode.BY_PERMISSION, "system:user:plain")).isNull();
    }

    @Test
    void nullModeDefaultsToMaskedAndNullTypeIsRejected() {
        assertThat(formatter.format(SensitiveType.MOBILE, "13812345678", null, "system:user:plain-mobile"))
                .isEqualTo("138****5678");
        verifyNoInteractions(permissionChecker);

        assertThatThrownBy(() -> formatter.format(null, "13812345678", MaskingMode.ALWAYS_MASKED, "a:b:c"))
                .isInstanceOf(InvalidParameterException.class);
    }
}
