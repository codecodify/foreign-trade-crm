package com.codecodify.crm.core.modules.customer.support.persistence;

/**
 * SQL LIKE 查询辅助，统一转义通配符与转义符，避免用户关键字被当成通配模式。
 */
public final class CustomerSqlLikes {

    private CustomerSqlLikes() {
    }

    /**
     * 去掉首尾空白并转义 \、% 和 _，生成前后带 % 的包含匹配模式；为空时返回 null。
     * 需配合 SQL 中的 {@code ESCAPE '\\'} 使用。
     */
    public static String containsPattern(String keyword) {
        if (keyword == null) {
            return null;
        }
        String trimmed = keyword.trim();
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
