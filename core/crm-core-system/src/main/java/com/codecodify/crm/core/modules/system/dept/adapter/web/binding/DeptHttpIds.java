package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import tools.jackson.databind.JsonNode;

/** HTTP ID 使用十进制字符串；兼容整数 JSON，所有入口都拒绝隐式截断和溢出。 */
public final class DeptHttpIds {

    private DeptHttpIds() {
    }

    /** 解析 JSON 节点（整数或十进制字符串）为非负 long ID。 */
    static long parse(JsonNode node, String field) {
        if (node != null && node.isIntegralNumber() && node.canConvertToLong() && node.asLong() >= 0) {
            return node.asLong();
        }
        if (node != null && node.isTextual()) {
            return parseText(node.asText(), field);
        }
        throw invalid(field);
    }

    /** 解析十进制字符串为非负 long，拒绝负数、前导零与溢出。 */
    public static long parseText(String value, String field) {
        if (value != null && value.matches("0|[1-9][0-9]*")) {
            try {
                return Long.parseLong(value);
            } catch (NumberFormatException ignored) {
                // 使用同一受控错误，不回传原始输入。
            }
        }
        throw invalid(field);
    }

    /** 构造统一的参数错误，不回显原始输入。 */
    private static IllegalArgumentException invalid(String field) {
        return new IllegalArgumentException(field + " 必须是非负十进制 long 整数");
    }

    /** 将 ID 格式化为十进制字符串，null 原样返回。 */
    public static String format(Long id) {
        return id == null ? null : id.toString();
    }
}
