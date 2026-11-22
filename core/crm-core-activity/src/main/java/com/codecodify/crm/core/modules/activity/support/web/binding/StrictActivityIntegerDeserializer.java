package com.codecodify.crm.core.modules.activity.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/**
 * 严格 32 位整数反序列化器：拒绝小数截断、字符串隐式强转与整数溢出。
 */
public final class StrictActivityIntegerDeserializer extends ValueDeserializer<Integer> {

    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        String field = parser.currentName() == null ? "value" : parser.currentName();
        return switch (node) {
            case JsonNode n when n.isIntegralNumber() && n.canConvertToInt() -> n.asInt();
            case null, default -> throw new InvalidParameterException(field + " 必须是 32 位整数");
        };
    }
}
