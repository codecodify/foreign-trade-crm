package com.codecodify.crm.core.modules.system.auth.adapter.web.response;

import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.auth.application.dto.LoginResult;

import java.time.Instant;
import java.util.Set;

/**
 * 登录成功响应：明文 Token 只此一次返回；userInfo 为本次身份快照（含权限集合）。
 * passwordChangeRequired 为 true 时客户端应引导改密，后端仍由 Guard 强制限制。
 */
public record AuthLoginResponse(String token, Instant expireTime, UserInfo userInfo,
                                boolean passwordChangeRequired) {

    public static AuthLoginResponse from(LoginResult result) {
        LoginUser user = result.userInfo();
        var userInfo = new UserInfo(Long.toString(user.id()),
                user.deptId() == null ? null : Long.toString(user.deptId()),
                user.permissions(), user.roleCodes(), user.passwordChangeRequired());
        return new AuthLoginResponse(result.token(), result.expireTime(), userInfo,
                result.passwordChangeRequired());
    }

    /** 登录身份的 HTTP 投影。雪花 ID 以字符串传输，部门可以为空。 */
    public record UserInfo(String id, String deptId, Set<String> permissions, Set<String> roleCodes,
                           boolean passwordChangeRequired) {
        public UserInfo {
            permissions = Set.copyOf(permissions);
            roleCodes = Set.copyOf(roleCodes);
        }
    }
}
