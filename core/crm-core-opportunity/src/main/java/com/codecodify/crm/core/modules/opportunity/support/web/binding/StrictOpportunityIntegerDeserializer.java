package com.codecodify.crm.core.modules.opportunity.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.math.BigInteger;

/**
 * 严格的 32 位整数反序列化器：仅接受 JSON 整数 Token，拒绝浮点数、布尔值或字符串自动强转。
 */
public final class StrictOpportunityIntegerDeserializer extends ValueDeserializer<Integer> {

    private static final BigInteger MIN_INT = BigInteger.valueOf(Integer.MIN_VALUE);
    private static final BigInteger MAX_INT = BigInteger.valueOf(Integer.MAX_VALUE);

    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        String field = currentFieldName(parser);
        if (parser.currentToken() != JsonToken.VALUE_NUMBER_INT) {
            throw new InvalidParameterException(field + " 必须是 32 位整数");
        }
        BigInteger value = parser.getBigIntegerValue();
        if (value.compareTo(MIN_INT) < 0 || value.compareTo(MAX_INT) > 0) {
            throw new InvalidParameterException(field + " 超出 32 位整数范围");
        }
        return value.intValueExact();
    }

    private static String currentFieldName(JsonParser parser) {
        String name = parser.currentName();
        return (name == null || name.isBlank()) ? "数值字段" : name;
    }
}
