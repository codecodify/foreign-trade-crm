package com.codecodify.crm.core.modules.system.sensitive.adapter.api;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.sensitive.application.SensitiveMasker;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/** 敏感字段统一格式化实现：供 Jackson 序列化和文件导出共用。 */
@Service
@RequiredArgsConstructor
public class SensitiveFormatterImpl implements SensitiveFormatter {

    private final PermissionChecker permissionChecker;

    @Override
    public String format(SensitiveType type, String value, MaskingMode mode, String permission) {
        if (type == null) {
            throw new InvalidParameterException("SensitiveType 不能为空");
        }
        if (value == null) {
            return null;
        }
        if (mode == MaskingMode.BY_PERMISSION
                && permission != null
                && !permission.isBlank()
                && permissionChecker.hasPermission(permission.trim())) {
            return value;
        }
        return SensitiveMasker.mask(type, value);
    }
}
