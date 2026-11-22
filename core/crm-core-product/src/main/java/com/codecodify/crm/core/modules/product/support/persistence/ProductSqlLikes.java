package com.codecodify.crm.core.modules.product.support.persistence;

/**
 * Product 模块 SQL LIKE 模糊查询转义辅助工具。
 */
public final class ProductSqlLikes {

    private ProductSqlLikes() {
    }

    public static String containsPattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return null;
        }
        String escaped = keyword.trim()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
