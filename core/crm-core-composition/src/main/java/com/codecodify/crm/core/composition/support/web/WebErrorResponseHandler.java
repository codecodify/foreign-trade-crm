package com.codecodify.crm.core.composition.support.web;

import com.codecodify.crm.core.common.error.BusinessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 业务错误到 HTTP 的统一映射。成功响应暂不包装统一信封，
 * 01 认证登录的统一响应层落地时再追加包装，错误体保持 {code, message} 形态。
 */
@RestControllerAdvice
public class WebErrorResponseHandler {

    public record ErrorBody(int code, String message) {
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorBody> business(BusinessException ex) {
        return ResponseEntity.badRequest()
                .body(new ErrorBody(ex.getErrorCode().code(), ex.getErrorCode().message()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> unreadableRequest(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(new ErrorBody(400, "请求体格式错误"));
    }

    @ExceptionHandler({IllegalArgumentException.class,
            MethodArgumentNotValidException.class,
            MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorBody> invalidRequest(Exception ex) {
        String message;
        if (ex instanceof MethodArgumentNotValidException validation
                && validation.getBindingResult().getFieldError() != null) {
            var error = validation.getBindingResult().getFieldError();
            message = error.getField() + " " + error.getDefaultMessage();
        } else {
            message = ex.getMessage();
        }
        return ResponseEntity.badRequest().body(new ErrorBody(400, message));
    }
}
