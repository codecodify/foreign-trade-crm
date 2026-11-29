package com.codecodify.crm.core.modules.receipt.support.persistence;

/**
 * Receipt 模块 SQL LIKE 通配符安全转义工具。
 */
public final class ReceiptSqlLikes {

    private ReceiptSqlLikes() {
    }

    public static String containsPattern(String rawKeyword) {
        if (rawKeyword == null) {
            return null;
        }
        String trimmed = rawKeyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        String escaped = trimmed
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
