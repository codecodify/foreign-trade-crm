package com.codecodify.crm.core.modules.system.support.web.binding;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.function.BiFunction;

/**
 * 局部更新 JSON 对象的字段读取工具，区分“未传字段 / 显式传 null / 传入新值”。
 */
public final class JsonObjectPatchReader {

    private JsonObjectPatchReader() {
    }

    /** 校验请求体确认为 JSON ObjectNode。 */
    public static ObjectNode requireObjectBody(JsonNode request) {
        if (!(request instanceof ObjectNode body)) {
            throw new InvalidParameterException("请求体必须是 JSON 对象");
        }
        return body;
    }

    /** 读取必填 ID 字段，未传或为 null 时直接报错。 */
    public static long requireLong(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null || node.isNull()) {
            throw new InvalidParameterException(field + " 不能为空");
        }
        return HttpIds.parse(node, field);
    }

    /** 读取字符串可选更新字段，非空非 null 时校验 JSON 类型为字符串。 */
    public static FieldChange<String> stringChange(ObjectNode body, String field) {
        return textChange(body, field, (text, name) -> text, "字符串");
    }

    /** 读取非负 long ID 可选更新字段。 */
    public static FieldChange<Long> longChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        return FieldChange.of(HttpIds.parse(node, field));
    }

    /** 读取 32 位整数可选更新字段。 */
    public static FieldChange<Integer> intChange(ObjectNode body, String field) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        return FieldChange.of(HttpIntegers.parse(node, field));
    }

    /** 读取文本格式的可选更新字段（如日期/时刻），交由调用方解析。 */
    public static <T> FieldChange<T> textChange(ObjectNode body, String field,
                                              BiFunction<String, String, T> parser,
                                              String expectedTypeLabel) {
        JsonNode node = body.get(field);
        if (node == null) {
            return FieldChange.absent();
        }
        if (node.isNull()) {
            return FieldChange.of(null);
        }
        if (!node.isTextual()) {
            throw new InvalidParameterException(field + " 必须是" + expectedTypeLabel);
        }
        return FieldChange.of(parser.apply(node.asText(), field));
    }
}
