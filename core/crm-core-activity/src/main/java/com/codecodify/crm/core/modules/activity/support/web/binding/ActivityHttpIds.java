package com.codecodify.crm.core.modules.activity.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;

/**
 * Activity 模块 HTTP ID 解析与十进制字符串格式化工具。
 */
public final class ActivityHttpIds {

    private ActivityHttpIds() {
    }

    static long parse(JsonNode node, String field) {
        return switch (node) {
            case JsonNode n when n.isIntegralNumber() && n.canConvertToLong() && n.asLong() >= 0 -> n.asLong();
            case JsonNode n when n.isTextual() -> parseText(n.asString(), field);
            case null, default -> throw invalid(field);
        };
    }

    public static long parsePositive(String value, String field) {
        long id = parseText(value, field);
        if (id <= 0) {
            throw new InvalidParameterException(field + " 必须大于 0");
        }
        return id;
    }

    public static Long parseOptionalPositive(String value, String field) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return parsePositive(value.trim(), field);
    }

    public static long parseText(String value, String field) {
        if (value != null && value.matches("0|[1-9][0-9]*")) {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException _) {
                // 不把原始超长输入拼入报错信息
            }
        }
        throw invalid(field);
    }

    private static InvalidParameterException invalid(String field) {
        return new InvalidParameterException(field + " 必须是非负十进制 long 整数");
    }

    public static String format(Long id) {
        return id == null ? null : id.toString();
    }
}
