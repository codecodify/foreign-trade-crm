package com.codecodify.crm.core.modules.activity.support.web.binding;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Activity 局部更新 JSON 对象的字段读取工具，区分“未传字段 / 显式传 null / 传入新值”。
 */
public final class ActivityJsonObjectPatchReader {

    private ActivityJsonObjectPatchReader() {
    }

    public static ObjectNode requireObjectBody(JsonNode request) {
        if (!(request instanceof ObjectNode body)) {
            throw new InvalidParameterException("请求体必须是 JSON 对象");
        }
        return body;
    }

    public static long requireLong(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null || node.isNull()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        return ActivityHttpIds.parse(node, field);
    }

    public static FieldChange<String> stringChange(ObjectNode body, String field) {
        return textChange(body, field, (text, _) -> text, "字符串");
    }

    public static FieldChange<Long> longChange(ObjectNode body, String field) {
        return readChange(body, field, node -> ActivityHttpIds.parse(node, field));
    }

    public static FieldChange<Integer> integerChange(ObjectNode body, String field) {
        return readChange(body, field, node -> {
            if (!node.isIntegralNumber() || !node.canConvertToInt()) {
                throw new InvalidParameterException(field + " 必须是 32 位整数");
            }
            return node.asInt();
        });
    }

    public static FieldChange<Instant> instantChange(ObjectNode body, String field) {
        return textChange(body, field, (text, name) -> {
            try {
                return Instant.parse(text.trim());
            } catch (DateTimeParseException _) {
                throw new InvalidParameterException(name + " 必须是合法的 ISO-8601 时间戳");
            }
        }, "ISO-8601 时间字符串");
    }

    public static <T> FieldChange<T> textChange(ObjectNode body, String field,
                                                BiFunction<String, String, T> parser,
                                                String expectedTypeLabel) {
        return readChange(body, field, node -> {
            if (!node.isTextual()) {
                throw new InvalidParameterException(field + " 必须是" + expectedTypeLabel);
            }
            return parser.apply(node.asString(), field);
        });
    }

    private static <T> FieldChange<T> readChange(ObjectNode body, String field, Function<JsonNode, T> mapper) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        return node.isNull() ? FieldChange.of(null) : FieldChange.of(mapper.apply(node));
    }
}
