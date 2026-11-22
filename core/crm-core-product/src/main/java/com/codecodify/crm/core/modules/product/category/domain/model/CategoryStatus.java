package com.codecodify.crm.core.modules.product.category.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 产品分类启停状态枚举：0 启用（ENABLED）、1 停用（DISABLED）。
 */
public enum CategoryStatus {

    ENABLED(0),
    DISABLED(1);

    private final int code;

    CategoryStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public boolean isEnabled() {
        return this == ENABLED;
    }

    public static CategoryStatus fromCode(int code) {
        return switch (code) {
            case 0 -> ENABLED;
            case 1 -> DISABLED;
            default -> throw new InvalidParameterException("不支持的分类状态：" + code);
        };
    }

    public static CategoryStatus fromCodeOrDefault(Integer code) {
        return code == null ? ENABLED : fromCode(code);
    }
}
