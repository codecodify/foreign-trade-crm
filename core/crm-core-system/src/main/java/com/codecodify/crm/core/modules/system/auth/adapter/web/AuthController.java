package com.codecodify.crm.core.modules.system.auth.adapter.web;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;
import com.codecodify.crm.core.modules.system.auth.adapter.web.request.AuthLoginRequest;
import com.codecodify.crm.core.modules.system.auth.adapter.web.response.AuthErrorBody;
import com.codecodify.crm.core.modules.system.auth.adapter.web.response.AuthLoginResponse;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginCommand;
import jakarta.annotation.security.PermitAll;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.TransactionException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 认证 HTTP 接口。登录为匿名端点（方法级 {@link PermitAll}，由统一匿名登记器审核后放行）；
 * 登出需登录。登录失败统一返回 401 与 {code, message}，不暴露账号是否存在。
 */
@RestController
@RequestMapping("/admin-api/system/auth")
public class AuthController {

    private static final String BEARER_PREFIX = "Bearer ";

    private final AuthApplicationService authService;

    public AuthController(AuthApplicationService authService) {
        this.authService = authService;
    }

    /** 账号密码登录；成功返回 Token 与身份快照，失败返回 401 统一错误体。 */
    @PostMapping("/login")
    @PermitAll
    public ResponseEntity<AuthLoginResponse> login(@Valid @RequestBody AuthLoginRequest request,
                                                    HttpServletRequest servlet) {
        LoginCommand command = new LoginCommand(request.username(), request.password(),
                servlet.getRemoteAddr(), servlet.getHeader("User-Agent"));
        return ResponseEntity.ok(AuthLoginResponse.from(authService.login(command)));
    }

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<AuthErrorBody> authBusinessError(BusinessException exception) {
        var error = exception.getErrorCode();
        var response = error == SystemErrorCodes.AUTH_LOGIN_FAILED
                ? ResponseEntity.status(HttpStatus.UNAUTHORIZED).header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                : ResponseEntity.badRequest();
        return response.body(new AuthErrorBody(error.code(), error.message()));
    }

    @ExceptionHandler({DataAccessException.class, TransactionException.class})
    public ResponseEntity<AuthErrorBody> authDatabaseUnavailable() {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(new AuthErrorBody(HttpStatus.SERVICE_UNAVAILABLE.value(), "服务暂不可用"));
    }

    /** 登出：吊销当前 Bearer 对应的会话；令牌已失效时幂等成功。 */
    @DeleteMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(name = "Authorization", required = false) String authorization) {
        String token = extractBearer(authorization);
        if (token != null) {
            authService.logout(token);
        }
        return ResponseEntity.noContent().build();
    }

    /** 从 Authorization 头提取 Bearer 令牌；缺失或格式不符返回 null。 */
    private static String extractBearer(String authorization) {
        if (authorization != null && authorization.startsWith(BEARER_PREFIX)) {
            String token = authorization.substring(BEARER_PREFIX.length()).trim();
            if (!token.isEmpty()) {
                return token;
            }
        }
        return null;
    }
}
