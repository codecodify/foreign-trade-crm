package com.codecodify.crm.core.modules.opportunity.support.web.binding;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * Opportunity 局部更新 JSON 对象的字段读取工具，区分“未传字段 / 显式传 null / 传入新值”。
 */
public final class OpportunityJsonObjectPatchReader {

    private OpportunityJsonObjectPatchReader() {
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
        return OpportunityHttpIds.parse(node, field);
    }

    public static FieldChange<String> stringChange(ObjectNode body, String field) {
        return textChange(body, field, (text, _) -> text, "字符串");
    }

    public static FieldChange<Long> longChange(ObjectNode body, String field) {
        return readChange(body, field, node -> OpportunityHttpIds.parse(node, field));
    }

    public static FieldChange<Integer> integerChange(ObjectNode body, String field) {
        return readChange(body, field, node -> {
            if (!node.isIntegralNumber() || !node.canConvertToInt()) {
                throw new InvalidParameterException(field + " 必须是 32 位整数");
            }
            return node.asInt();
        });
    }

    public static FieldChange<BigDecimal> decimalChange(ObjectNode body, String field) {
        return readChange(body, field, node -> {
            if (node.isNumber()) {
                return node.decimalValue();
            }
            if (node.isTextual()) {
                String text = node.asString().trim();
                if (text.isEmpty()) {
                    throw new InvalidParameterException(field + " 必须是有效十进制金额");
                }
                try {
                    return new BigDecimal(text);
                } catch (NumberFormatException _) {
                    throw new InvalidParameterException(field + " 必须是有效十进制金额");
                }
            }
            throw new InvalidParameterException(field + " 必须是数值或十进制字符串");
        });
    }

    public static FieldChange<LocalDate> localDateChange(ObjectNode body, String field) {
        return textChange(body, field, (text, name) -> {
            try {
                return LocalDate.parse(text.trim());
            } catch (DateTimeParseException _) {
                throw new InvalidParameterException(name + " 必须是合法的 yyyy-MM-dd 日期");
            }
        }, "yyyy-MM-dd 日期字符串");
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
