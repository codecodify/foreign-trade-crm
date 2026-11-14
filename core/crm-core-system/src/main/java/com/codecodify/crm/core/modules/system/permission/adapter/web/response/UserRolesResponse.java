package com.codecodify.crm.core.modules.system.permission.adapter.web.response;

import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;

import java.util.List;
import java.util.Set;

/** 目标用户已有角色响应；roleIds 为十进制字符串，按 ID 升序，含已绑定的禁用角色。 */
public record UserRolesResponse(String userId, List<String> roleIds) {

    public static UserRolesResponse of(long userId, Set<Long> roleIds) {
        List<String> ids = roleIds.stream().sorted().map(HttpIds::format).toList();
        return new UserRolesResponse(Long.toString(userId), ids);
    }
}
