package com.codecodify.crm.core.composition.support.web;

import com.codecodify.crm.core.modules.system.api.sensitive.Masking;
import com.codecodify.crm.core.modules.system.api.sensitive.MaskingMode;
import com.codecodify.crm.core.modules.system.sensitive.application.MaskingContextHolder;
import org.springframework.core.MethodParameter;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageConverter;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyAdvice;

import java.lang.reflect.Method;

/**
 * 统一响应脱敏模式切面：根据控制器方法或类上的 {@link Masking} 注解设置本次序列化模式。
 * <p>未显式标注时强制按 {@link MaskingMode#ALWAYS_MASKED} 输出，不接受任何请求参数切换明文。
 */
@RestControllerAdvice
public class MaskingResponseAdvice implements ResponseBodyAdvice<Object> {

    @Override
    public boolean supports(MethodParameter returnType, Class<? extends HttpMessageConverter<?>> converterType) {
        return true;
    }

    @Override
    public Object beforeBodyWrite(Object body, MethodParameter returnType, MediaType selectedContentType,
                                  Class<? extends HttpMessageConverter<?>> selectedConverterType,
                                  ServerHttpRequest request, ServerHttpResponse response) {
        MaskingContextHolder.setMode(resolveMode(returnType));
        return body;
    }

    private static MaskingMode resolveMode(MethodParameter returnType) {
        Method method = returnType.getMethod();
        Masking annotation = method == null
                ? null
                : AnnotatedElementUtils.findMergedAnnotation(method, Masking.class);
        if (annotation == null) {
            annotation = AnnotatedElementUtils.findMergedAnnotation(returnType.getContainingClass(), Masking.class);
        }
        return annotation == null ? MaskingMode.ALWAYS_MASKED : annotation.value();
    }
}
