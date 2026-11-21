package com.codecodify.crm.core.modules.customer.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;

/**
 * HTTP ID 解析与格式化工具。ID 统一以十进制字符串输出，同时兼容整数 JSON，拒绝隐式截断和溢出。
 */
public final class CustomerHttpIds {

    private CustomerHttpIds() {
    }

    /** 解析 JSON 节点（整数或十进制字符串）为非负 long，保留包内可见性。 */
    static long parse(JsonNode node, String field) {
        return switch (node) {
            case JsonNode n when n.isIntegralNumber() && n.canConvertToLong() && n.asLong() >= 0 -> n.asLong();
            case JsonNode n when n.isTextual() -> parseText(n.asString(), field);
            case null, default -> throw invalid(field);
        };
    }

    /** 解析十进制字符串为正 long，拒绝 0、负数、前导零和溢出。 */
    public static long parsePositive(String value, String field) {
        long id = parseText(value, field);
        if (id <= 0) {
            throw new InvalidParameterException(field + " 必须大于 0");
        }
        return id;
    }

    /** 解析十进制字符串为非负 long，拒绝负数、前导零和溢出。 */
    public static long parseText(String value, String field) {
        if (value != null && value.matches("0|[1-9][0-9]*")) {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException _) {
                // 不把原始超长输入拼入报错信息。
            }
        }
        throw invalid(field);
    }

    private static InvalidParameterException invalid(String field) {
        return new InvalidParameterException(field + " 必须是非负十进制 long 整数");
    }

    /** 将 ID 格式化为十进制字符串，null 原样返回。 */
    public static String format(Long id) {
        return id == null ? null : id.toString();
    }
}
