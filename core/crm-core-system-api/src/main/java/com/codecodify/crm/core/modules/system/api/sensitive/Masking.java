package com.codecodify.crm.core.modules.system.api.sensitive;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Controller 端点响应输出模式注解。
 * 标注在方法或类上，指定该端点返回数据时的脱敏模式。未声明时默认按 ALWAYS_MASKED 处理。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface Masking {

    /** 脱敏输出模式，缺省为 ALWAYS_MASKED。 */
    MaskingMode value() default MaskingMode.ALWAYS_MASKED;
}
