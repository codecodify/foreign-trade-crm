package com.codecodify.crm.core.modules.customer.transfer.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 客户转移后原负责人的权限留存策略：
 * {@link #REMOVE} 完全移出；{@link #READ_ONLY} 转为只读协作成员（20）；{@link #READ_WRITE} 转为读写协作成员（10）。
 */
public enum OldOwnerPermissionStrategy {

    REMOVE,
    READ_ONLY,
    READ_WRITE;

    public static OldOwnerPermissionStrategy fromCodeOrDefault(String raw) {
        if (raw == null || raw.isBlank()) {
            return REMOVE;
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "REMOVE" -> REMOVE;
            case "READ_ONLY" -> READ_ONLY;
            case "READ_WRITE" -> READ_WRITE;
            default -> throw new InvalidParameterException("未知的原负责人权限留存策略：" + raw);
        };
    }
}
