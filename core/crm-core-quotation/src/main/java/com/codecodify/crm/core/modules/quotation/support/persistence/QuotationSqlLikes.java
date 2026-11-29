package com.codecodify.crm.core.modules.quotation.support.persistence;

/**
 * Quotation 模块内部 SQL LIKE 转义工具，防止关键词中的 {@code %}、{@code _}、{@code \} 被当作通配符。
 */
public final class QuotationSqlLikes {

    private QuotationSqlLikes() {
    }

    public static String containsPattern(String rawKeyword) {
        if (rawKeyword == null) {
            return null;
        }
        String trimmed = rawKeyword.trim();
        if (trimmed.isEmpty()) {
            return null;
        }
        StringBuilder sb = new StringBuilder(trimmed.length() + 4);
        sb.append('%');
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch == '\\' || ch == '%' || ch == '_') {
                sb.append('\\');
            }
            sb.append(ch);
        }
        sb.append('%');
        return sb.toString();
    }
}
