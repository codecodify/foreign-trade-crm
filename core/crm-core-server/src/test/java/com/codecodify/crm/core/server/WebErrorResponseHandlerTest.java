package com.codecodify.crm.core.server;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.ErrorBody;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.composition.support.web.WebErrorResponseHandler;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** 全局异常处理器响应映射测试。 */
class WebErrorResponseHandlerTest {

    private final WebErrorResponseHandler handler = new WebErrorResponseHandler();

    @Test
    void preservesControlledMessageForInvalidParameterException() {
        ResponseEntity<ErrorBody> response = handler.invalidParameter(new InvalidParameterException("status 只接受 0 或 1"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(new ErrorBody(400, "status 只接受 0 或 1"));
    }

    @Test
    void sanitizesRawIllegalArgumentException() {
        ResponseEntity<ErrorBody> response = handler.unsafeInvalidArgument(
                new IllegalArgumentException("internal java.lang.String index detail"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isEqualTo(new ErrorBody(400, "请求参数不合法"));
    }

    @Test
    void mapsLoginFailureBusinessExceptionToUnauthorizedWithBearerChallenge() {
        ResponseEntity<ErrorBody> response = handler.business(new BusinessException(SystemErrorCodes.AUTH_LOGIN_FAILED));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getHeaders().getFirst(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(response.getBody()).isEqualTo(new ErrorBody(
                SystemErrorCodes.AUTH_LOGIN_FAILED.code(),
                SystemErrorCodes.AUTH_LOGIN_FAILED.message()));
    }

    @Test
    void mapsDataAccessFailureToServiceUnavailable() {
        ResponseEntity<ErrorBody> response = handler.databaseUnavailable(
                new DataAccessResourceFailureException("connection refused"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
        assertThat(response.getBody()).isEqualTo(new ErrorBody(503, "服务暂不可用"));
    }

    @Test
    void rethrowsAccessDeniedExceptionForSecurityFilterHandling() {
        AccessDeniedException denied = new AccessDeniedException("forbidden");
        assertThatThrownBy(() -> handler.unexpected(denied)).isSameAs(denied);
    }

    @Test
    void masksUnexpectedExceptionAsInternalServerError() throws Exception {
        ResponseEntity<ErrorBody> response = handler.unexpected(new RuntimeException("sensitive sql error"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isEqualTo(new ErrorBody(500, "系统繁忙，请稍后重试"));
    }
}
