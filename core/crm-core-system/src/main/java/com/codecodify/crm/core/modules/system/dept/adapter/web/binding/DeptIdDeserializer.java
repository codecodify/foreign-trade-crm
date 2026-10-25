package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;

/** 创建请求与更新绑定共用 ID 规则；null 的可用性由字段约束决定。 */
public final class DeptIdDeserializer extends ValueDeserializer<Long> {

    /** 将 JSON 中的 ID 解析为非负 long，非法时报告输入不匹配。 */
    @Override
    public Long deserialize(JsonParser parser, DeserializationContext context) {
        try {
            return DeptHttpIds.parse(context.readTree(parser), "ID");
        } catch (IllegalArgumentException exception) {
            return context.reportInputMismatch(Long.class, "ID 必须是非负十进制 long 整数");
        }
    }
}
