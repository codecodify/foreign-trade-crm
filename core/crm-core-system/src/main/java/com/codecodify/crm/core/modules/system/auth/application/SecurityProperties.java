package com.codecodify.crm.core.modules.system.auth.application;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 认证与安全配置（crm.system.security）。Token 有效期与续期阈值、登录失败锁定规则，
 * 以及部署注入的管理员初始密码（不写入源码、迁移或文档；缺省不自动初始化管理员）。
 */
@ConfigurationProperties(prefix = "crm.system.security")
public class SecurityProperties {

    /** 登录 Token 初始有效期（天）。 */
    private int tokenExpireDays = 7;
    /** 剩余不足该天数时滑动续期为当前时间后一个完整有效期。 */
    private int tokenRefreshThresholdDays = 1;
    /** 同账号连续失败次数上限，达到即锁定。 */
    private int loginFailureLimit = 5;
    /** 锁定窗口（分钟）。 */
    private int loginLockMinutes = 10;
    /** 部署注入的管理员初始密码；缺省时不自动初始化管理员账号。 */
    private String adminInitialPassword;

    public int getTokenExpireDays() {
        return tokenExpireDays;
    }

    public void setTokenExpireDays(int tokenExpireDays) {
        this.tokenExpireDays = tokenExpireDays;
    }

    public int getTokenRefreshThresholdDays() {
        return tokenRefreshThresholdDays;
    }

    public void setTokenRefreshThresholdDays(int tokenRefreshThresholdDays) {
        this.tokenRefreshThresholdDays = tokenRefreshThresholdDays;
    }

    public int getLoginFailureLimit() {
        return loginFailureLimit;
    }

    public void setLoginFailureLimit(int loginFailureLimit) {
        this.loginFailureLimit = loginFailureLimit;
    }

    public int getLoginLockMinutes() {
        return loginLockMinutes;
    }

    public void setLoginLockMinutes(int loginLockMinutes) {
        this.loginLockMinutes = loginLockMinutes;
    }

    public String getAdminInitialPassword() {
        return adminInitialPassword;
    }

    public void setAdminInitialPassword(String adminInitialPassword) {
        this.adminInitialPassword = adminInitialPassword;
    }
}
