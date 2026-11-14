package com.codecodify.crm.core.modules.system.api.auth;

import java.util.Optional;

/**
 * 当前登录用户读取入口，内部从 Spring Security 上下文取值，但不向上游暴露框架类型。
 * 注意 Spring Security 的匿名身份也可能使 {@code Authentication.isAuthenticated()} 为 true，
 * 未登录或匿名访问时 {@link #getCurrentUser()} 返回空，{@link #requireLogin()} 会直接报错。
 */
public interface CurrentUserAccessor {

    /** 已登录时返回当前用户信息，否则返回空。 */
    Optional<LoginUser> getCurrentUser();

    /** 获取当前登录用户，未登录时抛出业务异常。 */
    LoginUser requireLogin();
}
