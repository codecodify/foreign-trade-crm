package com.codecodify.crm.core.modules.product.support.web.binding;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/**
 * 严格 ID 反序列化器：支持十进制字符串或非负整数，拒绝浮点数、布尔值与超长溢出。
 */
public final class StrictProductIdDeserializer extends ValueDeserializer<Long> {

    @Override
    public Long deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        String field = parser.currentName() == null ? "id" : parser.currentName();
        return ProductHttpIds.parse(node, field);
    }
}
