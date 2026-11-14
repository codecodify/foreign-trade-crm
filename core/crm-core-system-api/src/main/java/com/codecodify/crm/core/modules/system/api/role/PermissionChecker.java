package com.codecodify.crm.core.modules.system.api.role;

/**
 * 功能权限校验接口，基于当前请求持有的登录用户信息做纯内存判断，不查库也不跨请求缓存。
 * 会先确认已真实登录且账号无需强制改密，再校验权限编码（格式为“模块:资源:动作”，不使用 ROLE_ 前缀或角色名）；
 * 未登录、匿名访问或传入空权限集合均返回 false。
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
