package com.codecodify.crm.core.modules.system.api.auth;

import java.util.Optional;

/**
 * 当前登录身份的公开读取入口，适配 Spring Security 的 {@code SecurityContext}，
 * 但不向消费者暴露框架身份类型。匿名或框架身份（无真实 CRM 登录）时
 * {@link #getCurrentUser()} 返回空；{@link #requireLogin()} 在缺少真实身份时失败，
 * 不能以 {@code Authentication.isAuthenticated()} 判真（框架匿名身份也可能为 true）。
 */
public interface CurrentUserAccessor {

    /** 存在真实登录身份时返回快照，否则返回空。 */
    Optional<LoginUser> getCurrentUser();

    /** 取当前登录身份；缺少真实 CRM 身份时抛异常，不返回框架匿名身份。 */
    LoginUser requireLogin();
}
