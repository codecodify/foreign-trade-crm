package com.codecodify.crm.core.modules.opportunity.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

import java.math.BigInteger;

/**
 * 严格的雪花 ID 反序列化器：仅接受 64 位整数或十进制整数字符串。
 */
public final class StrictOpportunityIdDeserializer extends ValueDeserializer<Long> {

    private static final BigInteger MIN_LONG = BigInteger.valueOf(Long.MIN_VALUE);
    private static final BigInteger MAX_LONG = BigInteger.valueOf(Long.MAX_VALUE);

    @Override
    public Long deserialize(JsonParser parser, DeserializationContext context) {
        String field = currentFieldName(parser);
        JsonToken token = parser.currentToken();
        if (token == JsonToken.VALUE_NUMBER_INT) {
            BigInteger value = parser.getBigIntegerValue();
            if (value.compareTo(MIN_LONG) < 0 || value.compareTo(MAX_LONG) > 0) {
                throw new InvalidParameterException(field + " 超出 64 位整数范围");
            }
            return value.longValueExact();
        }
        if (token == JsonToken.VALUE_STRING) {
            return OpportunityHttpIds.parseText(parser.getString(), field);
        }
        throw new InvalidParameterException(field + " 必须是 64 位整数或数字字符串");
    }

    private static String currentFieldName(JsonParser parser) {
        String name = parser.currentName();
        return (name == null || name.isBlank()) ? "id" : name;
    }
}
