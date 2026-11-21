package com.codecodify.crm.core.composition.support.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.ErrorBody;
import com.codecodify.crm.core.common.error.ErrorCode;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

/**
 * 全局异常到 HTTP 响应的统一映射，所有接口共用 {code, message} 错误响应结构。
 */
@RestControllerAdvice
public class WebErrorResponseHandler {

    private static final Logger log = LoggerFactory.getLogger(WebErrorResponseHandler.class);

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorBody> business(BusinessException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        int status = errorCode.httpStatus();
        ResponseEntity.BodyBuilder builder = ResponseEntity.status(status);
        if (status == HttpStatus.UNAUTHORIZED.value()) {
            builder.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        return builder.body(new ErrorBody(errorCode.code(), errorCode.message()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorBody> unreadableRequest(HttpMessageNotReadableException exception) {
        return ResponseEntity.badRequest().body(new ErrorBody(400, "请求体格式错误"));
    }

    @ExceptionHandler(InvalidParameterException.class)
    public ResponseEntity<ErrorBody> invalidParameter(InvalidParameterException ex) {
        return ResponseEntity.badRequest().body(new ErrorBody(400, ex.getMessage()));
    }

    @ExceptionHandler({MethodArgumentNotValidException.class, MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorBody> invalidRequest(Exception ex) {
        String message = switch (ex) {
            case MethodArgumentNotValidException v when v.getFieldError() != null ->
                    v.getFieldError().getField() + " " + v.getFieldError().getDefaultMessage();
            case MissingServletRequestParameterException m -> "缺少请求参数: " + m.getParameterName();
            default -> "请求参数不合法";
        };
        return ResponseEntity.badRequest().body(new ErrorBody(400, message));
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<ErrorBody> unsafeInvalidArgument(Exception ex) {
        // 不把内部 JDK 或框架异常细节直接暴露给前端，只记录服务端日志。
        log.debug("请求参数绑定或校验失败", ex);
        return ResponseEntity.badRequest().body(new ErrorBody(400, "请求参数不合法"));
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<ErrorBody> databaseUnavailable(Exception ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof AccessDeniedException ade) {
                throw ade;
            }
            if (cause instanceof AuthenticationException ae) {
                throw ae;
            }
            cause = cause.getCause();
        }
        log.error("请求处理时发生数据访问异常", ex);
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ErrorBody(HttpStatus.SERVICE_UNAVAILABLE.value(), "服务暂不可用"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorBody> unexpected(Exception ex) throws Exception {
        // Spring Security 的鉴权和认证异常必须继续向外抛出，交由安全过滤器链处理为 401/403。
        if (ex instanceof AccessDeniedException || ex instanceof AuthenticationException) {
            throw ex;
        }
        log.error("未处理的请求异常", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorBody(HttpStatus.INTERNAL_SERVER_ERROR.value(), "系统繁忙，请稍后重试"));
    }
}
