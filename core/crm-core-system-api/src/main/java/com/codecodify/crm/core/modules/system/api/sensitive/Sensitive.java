package com.codecodify.crm.core.modules.system.api.sensitive;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 响应对象敏感字段脱敏标记注解。
 * 支持标注在 DTO 字段、Record 组件以及 Getter 方法上。
 */
@Documented
@Target({ElementType.FIELD, ElementType.RECORD_COMPONENT, ElementType.METHOD})
@Retention(RetentionPolicy.RUNTIME)
public @interface Sensitive {

    /** 敏感字段类型。 */
    SensitiveType type();

    /** 允许查看明文的功能权限串，空表示无对应明文权限（即始终打码）。 */
    String permission() default "";
}
