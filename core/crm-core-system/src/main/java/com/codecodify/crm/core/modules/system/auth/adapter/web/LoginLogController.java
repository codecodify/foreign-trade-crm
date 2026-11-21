package com.codecodify.crm.core.modules.system.auth.adapter.web;

import com.codecodify.crm.core.modules.system.auth.adapter.web.request.LoginLogPageRequest;
import com.codecodify.crm.core.modules.system.auth.adapter.web.response.LoginLogPageResponse;
import com.codecodify.crm.core.modules.system.auth.adapter.web.response.LoginLogResponse;
import com.codecodify.crm.core.modules.system.auth.application.AuthApplicationService;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginLogPageView;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 登录日志查询 HTTP 接口。 */
@RestController
@RequestMapping("/admin-api/system/login-log")
@RequiredArgsConstructor
public class LoginLogController {

    private final AuthApplicationService authService;

    /** 分页查询登录审计日志，支持按账号、IP、结果状态及时间区间过滤。 */
    @GetMapping("/page")
    @PreAuthorize("@permission.hasPermission('system:login-log:query')")
    public LoginLogPageResponse page(LoginLogPageRequest request) {
        LoginLogPageView page = authService.getLoginLogPage(request == null ? null : request.toQuery());
        return new LoginLogPageResponse(page.total(), page.items().stream().map(LoginLogResponse::from).toList());
    }
}
