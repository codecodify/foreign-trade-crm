package com.codecodify.crm.core.modules.system.user.domain.model;

/** 登录账号值对象：唯一且创建后不可修改，长度与非空规则在此收口。 */
public record Username(String value) {

    /** 账号最大长度。 */
    public static final int MAX_LENGTH = 64;

    /** 校验账号非空且不超长。 */
    public Username {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("username 不能为空");
        }
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("username 最长 " + MAX_LENGTH);
        }
    }
}
