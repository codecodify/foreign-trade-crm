package com.codecodify.crm.core.modules.system.support.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** 按 JSON 类型绑定 32 位整数，null 交给请求校验或默认值处理。 */
public final class StrictIntegerDeserializer extends ValueDeserializer<Integer> {

    /** 将 JSON 整数字段解析为 32 位 int，非法时报告输入不匹配。 */
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        try {
            return HttpIntegers.parse(context.readTree(parser), "字段");
        } catch (InvalidParameterException exception) {
            return context.reportInputMismatch(Integer.class, "字段必须是有符号 32 位 JSON 整数");
        }
    }
}
