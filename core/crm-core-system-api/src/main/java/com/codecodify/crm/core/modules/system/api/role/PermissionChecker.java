package com.codecodify.crm.core.modules.system.api.role;

/**
 * 功能权限判断契约，对本次请求的登录身份快照做纯内存判断，不查库、不跨请求缓存。
 * 先确认真实登录、账号非待改密状态，再判断权限集合；匿名、空参数集合均返回 false，
 * 不把框架匿名身份当作有效员工。Core 业务功能统一使用权限串（三段 模块:资源:动作），
 * 不把 ROLE_ 前缀或角色名称当成权限串。
 */
public interface PermissionChecker {

    /** 当前身份是否拥有给定权限串。 */
    boolean hasPermission(String permission);

    /** 当前身份是否拥有任意一个给定权限串；空集合返回 false。 */
    boolean hasAnyPermissions(String... permissions);

    /** 当前身份是否拥有给定角色编码（供明确的角色判断场景）。 */
    boolean hasRole(String roleCode);

    /** 当前身份是否拥有任意一个给定角色编码；空集合返回 false。 */
    boolean hasAnyRoles(String... roleCodes);
}
