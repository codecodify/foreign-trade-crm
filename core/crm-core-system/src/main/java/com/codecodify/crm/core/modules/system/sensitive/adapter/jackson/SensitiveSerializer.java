package com.codecodify.crm.core.modules.system.sensitive.adapter.jackson;

import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveType;
import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.SerializationContext;
import tools.jackson.databind.ValueSerializer;

/**
 * Jackson 3 属性级敏感字段序列化器。
 * <p>仅持有字段注解元数据（类型与明文权限串），运行时从 {@link MaskingContextHolder} 读取本次输出模式，
 * 不缓存任何当前用户或单次请求状态。
 */
public class SensitiveSerializer extends ValueSerializer<Object> {

    private final SensitiveType type;
    private final String permission;
    private final SensitiveFormatter formatter;

    public SensitiveSerializer(SensitiveType type, String permission, SensitiveFormatter formatter) {
        this.type = type;
        this.permission = permission;
        this.formatter = formatter;
    }

    @Override
    public void serialize(Object value, JsonGenerator gen, SerializationContext ctxt) throws JacksonException {
        if (value == null) {
            gen.writeNull();
            return;
        }
        String formatted = formatter.format(type, value.toString(), MaskingContextHolder.getMode(), permission);
        if (formatted == null) {
            gen.writeNull();
            return;
        }
        gen.writeString(formatted);
    }
}
