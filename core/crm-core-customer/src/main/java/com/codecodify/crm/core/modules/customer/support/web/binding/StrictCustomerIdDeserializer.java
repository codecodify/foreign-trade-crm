package com.codecodify.crm.core.modules.customer.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/**
 * 请求体中的 ID 反序列化，同时接受十进制字符串和整数，解析为非负 long。
 */
public final class StrictCustomerIdDeserializer extends ValueDeserializer<Long> {

    @Override
    public Long deserialize(JsonParser parser, DeserializationContext context) {
        try {
            return CustomerHttpIds.parse(context.readTree(parser), "ID");
        } catch (InvalidParameterException exception) {
            return context.reportInputMismatch(Long.class, "ID 必须是非负十进制 long 整数");
        }
    }
}
