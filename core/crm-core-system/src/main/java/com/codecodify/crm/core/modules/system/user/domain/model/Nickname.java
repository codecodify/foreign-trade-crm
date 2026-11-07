package com.codecodify.crm.core.modules.system.user.domain.model;

/** 显示名（真实姓名）值对象，保持非空与长度规则。 */
public record Nickname(String value) {

    /** 显示名最大长度。 */
    public static final int MAX_LENGTH = 64;

    /** 校验显示名非空且不超长。 */
    public Nickname {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("nickname 不能为空");
        }
        if (value.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("nickname 最长 " + MAX_LENGTH);
        }
    }
}
