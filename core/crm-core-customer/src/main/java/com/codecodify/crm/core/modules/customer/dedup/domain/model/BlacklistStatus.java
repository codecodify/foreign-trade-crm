package com.codecodify.crm.core.modules.customer.dedup.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 建档黑名单启停状态：0 启用（ENABLED）、1 停用（DISABLED）。
 */
public enum BlacklistStatus {

    ENABLED(0),
    DISABLED(1);

    private final int code;

    BlacklistStatus(int code) {
        this.code = code;
    }

    public int code() {
        return code;
    }

    public boolean isEnabled() {
        return this == ENABLED;
    }

    public static BlacklistStatus fromCodeOrDefault(Integer code) {
        return code == null ? ENABLED : fromCode(code);
    }

    public static BlacklistStatus fromCode(int code) {
        return switch (code) {
            case 0 -> ENABLED;
            case 1 -> DISABLED;
            default -> throw new InvalidParameterException("status 只允许 0（启用）或 1（停用）");
        };
    }
}
