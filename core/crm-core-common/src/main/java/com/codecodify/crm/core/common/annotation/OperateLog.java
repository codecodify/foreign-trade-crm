package com.codecodify.crm.core.common.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 业务操作日志记录注解。定义在 Common 模块（纯 Java），切面拦截与落库尚未实现，目前没有调用方。
 * 导出等关键业务操作标注此注解，仅记录操作人、时间、安全筛选摘要、条数与结果，禁止记录明文敏感信息或凭据。
 */
@Documented
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface OperateLog {

    /** 操作模块或业务描述。 */
    String module() default "";

    /** 操作类型或动作描述。 */
    String type() default "";

    /** 操作动作标识（如 export）。 */
    String action() default "";

    /** 操作说明。 */
    String description() default "";
}
