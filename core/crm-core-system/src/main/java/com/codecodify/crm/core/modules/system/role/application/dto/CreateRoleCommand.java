package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 新建角色命令；编码创建后固定，dataScope 固定写入 5（仅本人）。 */
public record CreateRoleCommand(String code, String name, Integer sort, String remark) {

    private static final int MAX_LEN = 64;

    public CreateRoleCommand {
        code = requireCode(code);
        name = requireName(name);
        sort = sort == null ? 0 : sort;
        if (sort < 0) {
            throw new InvalidParameterException("sort 必须是非负整数");
        }
        remark = requireRemark(remark);
    }

    static String requireCode(String code) {
        if (code == null || code.isBlank()) {
            throw new InvalidParameterException("code 不能为空");
        }
        String trimmed = code.trim();
        if (trimmed.length() > MAX_LEN || !trimmed.matches("[A-Z][A-Z0-9_]*")) {
            throw new InvalidParameterException("code 须以大写字母开头，仅含大写字母、数字和下划线，最长 " + MAX_LEN);
        }
        return trimmed;
    }

    static String requireName(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > MAX_LEN) {
            throw new InvalidParameterException("name 最长 " + MAX_LEN + " 个字符");
        }
        return trimmed;
    }

    static String requireRemark(String remark) {
        if (remark == null) {
            return null;
        }
        if (remark.length() > 500) {
            throw new InvalidParameterException("remark 最多 500 个字符");
        }
        return remark;
    }
}
