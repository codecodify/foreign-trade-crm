package com.codecodify.crm.core.modules.activity.support.web.binding;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/**
 * 严格 ID 反序列化器：支持十进制字符串或非负整数，拒绝浮点数、布尔值与超长溢出。
 */
public final class StrictActivityIdDeserializer extends ValueDeserializer<Long> {

    @Override
    public Long deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        String field = parser.currentName() == null ? "id" : parser.currentName();
        return ActivityHttpIds.parse(node, field);
    }
}
