package com.codecodify.crm.core.modules.customer.support.web.binding;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ValueDeserializer;

/**
 * 请求体中的有符号 32 位整数严格反序列化器，拒绝小数、指数、布尔值、字符串与溢出。
 */
public final class StrictCustomerIntegerDeserializer extends ValueDeserializer<Integer> {

    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        JsonNode node = context.readTree(parser);
        if (node != null && node.isIntegralNumber() && node.canConvertToInt()) {
            return node.asInt();
        }
        return context.reportInputMismatch(Integer.class, "字段必须是有符号 32 位 JSON 整数");
    }
}
