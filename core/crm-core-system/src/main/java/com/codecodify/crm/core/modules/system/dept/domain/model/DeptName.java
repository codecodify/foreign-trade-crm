package com.codecodify.crm.core.modules.system.dept.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 部门名称值对象，保持现有名称长度与非空规则。 */
public record DeptName(String value) {

    /** 名称最大长度。 */
    public static final int MAX_LENGTH = 64;

    /** 校验名称非空且不超长。 */
    public DeptName {
        if (value == null || value.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (value.length() > MAX_LENGTH) {
            throw new InvalidParameterException("name 最长 " + MAX_LENGTH);
        }
    }
}
