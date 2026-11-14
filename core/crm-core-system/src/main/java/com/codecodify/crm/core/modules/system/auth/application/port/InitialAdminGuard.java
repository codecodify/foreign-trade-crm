package com.codecodify.crm.core.modules.system.auth.application.port;

/** 初始管理员判断接口：用于识别约定的 admin 登录名及有效的 BOSS 角色绑定，防止误删或误禁用。 */
public interface InitialAdminGuard {

    /** 初始化约定的管理员登录名；与部署初始化保持一致。 */
    String ADMIN_USERNAME = "admin";

    /** 在持有用户行锁的事务内检查登录名是否为 admin，且是否持有有效 BOSS 绑定。 */
    boolean isInitialAdmin(long userId);
}
