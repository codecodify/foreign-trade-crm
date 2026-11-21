package com.codecodify.crm.core.modules.system.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;

/**
 * 有符号 32 位 JSON 整数解析，拒绝小数、指数、字符串与溢出，仅在绑定包内部使用。
 */
final class HttpIntegers {

    private HttpIntegers() {
    }

    static int parse(JsonNode node, String field) {
        return switch (node) {
            case JsonNode n when n.isIntegralNumber() && n.canConvertToInt() -> n.asInt();
            case null, default -> throw new InvalidParameterException(field + " 必须是整数");
        };
    }
}
