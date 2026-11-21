package com.codecodify.crm.core.modules.system.sensitive.adapter.jackson;

import com.codecodify.crm.core.modules.system.api.sensitive.Sensitive;
import com.codecodify.crm.core.modules.system.api.sensitive.SensitiveFormatter;
import org.springframework.stereotype.Component;
import tools.jackson.databind.BeanDescription;
import tools.jackson.databind.SerializationConfig;
import tools.jackson.databind.module.SimpleModule;
import tools.jackson.databind.ser.BeanPropertyWriter;
import tools.jackson.databind.ser.ValueSerializerModifier;

import java.lang.reflect.RecordComponent;
import java.util.List;

/**
 * Jackson 3 脱敏模块，由 Spring Boot 4 自动装配进全局 {@code JsonMapper}。
 * <p>同时检查字段/Getter 与 Java {@code record} 组件上的 {@link Sensitive} 注解，确保 record 响应 DTO 注解生效。
 */
@Component
public class SensitiveJacksonModule extends SimpleModule {

    public SensitiveJacksonModule(SensitiveFormatter formatter) {
        super("CrmSensitiveModule");
        setSerializerModifier(new SensitiveSerializerModifier(formatter));
    }

    private static final class SensitiveSerializerModifier extends ValueSerializerModifier {

        private final SensitiveFormatter formatter;

        private SensitiveSerializerModifier(SensitiveFormatter formatter) {
            this.formatter = formatter;
        }

        @Override
        public List<BeanPropertyWriter> changeProperties(SerializationConfig config,
                                                         BeanDescription.Supplier beanDescRef,
                                                         List<BeanPropertyWriter> beanProperties) {
            Class<?> beanClass = beanDescRef.getBeanClass();
            for (BeanPropertyWriter writer : beanProperties) {
                Sensitive sensitive = resolveAnnotation(writer, beanClass);
                if (sensitive == null) {
                    continue;
                }
                if (!CharSequence.class.isAssignableFrom(writer.getType().getRawClass())) {
                    throw new IllegalStateException("@Sensitive 仅支持字符序列字段："
                            + beanClass.getName() + "#" + writer.getName());
                }
                writer.assignSerializer(new SensitiveSerializer(sensitive.type(), sensitive.permission(), formatter));
            }
            return beanProperties;
        }

        private static Sensitive resolveAnnotation(BeanPropertyWriter writer, Class<?> beanClass) {
            Sensitive ann = writer.getAnnotation(Sensitive.class);
            if (ann != null) {
                return ann;
            }
            ann = writer.getContextAnnotation(Sensitive.class);
            if (ann != null) {
                return ann;
            }
            if (beanClass.isRecord()) {
                for (RecordComponent component : beanClass.getRecordComponents()) {
                    if (component.getName().equals(writer.getName())) {
                        return component.getAnnotation(Sensitive.class);
                    }
                }
            }
            return null;
        }
    }
}
