package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** 创建请求的整数绑定；null 保留给创建命令的原有默认值规则处理。 */
public final class DeptIntegerDeserializer extends ValueDeserializer<Integer> {

    /** 将 JSON 整数字段解析为 32 位 int，非法时报告输入不匹配。 */
    @Override
    public Integer deserialize(JsonParser parser, DeserializationContext context) {
        try {
            return DeptHttpIntegers.parse(context.readTree(parser), "字段");
        } catch (IllegalArgumentException exception) {
            return context.reportInputMismatch(Integer.class, "字段必须是有符号 32 位 JSON 整数");
        }
    }
}
