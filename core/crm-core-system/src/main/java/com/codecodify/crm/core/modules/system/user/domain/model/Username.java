package com.codecodify.crm.core.modules.system.user.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 登录账号值对象：唯一且创建后不可修改，统一在此校验非空与长度。 */
public record Username(String value) {

    /** 账号最大长度。 */
    public static final int MAX_LENGTH = 64;

    /** 校验账号非空且不超长。 */
    public Username {
        if (value == null || value.isBlank()) {
            throw new InvalidParameterException("username 不能为空");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidParameterException("username 最长 " + MAX_LENGTH);
        }
    }
}
