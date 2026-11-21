package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.regex.Pattern;

/** 新建菜单命令。 */
public record CreateMenuCommand(
        Long parentId,
        String name,
        Integer type,
        String perms,
        String path,
        String icon,
        Integer sort,
        Integer status) {

    public static final int TYPE_DIRECTORY = 1;
    public static final int TYPE_MENU = 2;
    public static final int TYPE_BUTTON = 3;
    public static final int STATUS_ENABLED = 0;
    public static final int STATUS_DISABLED = 1;

    private static final Pattern PERM_PATTERN = Pattern.compile("^[a-z][a-z0-9-]*:[a-z][a-z0-9-]*:[a-z][a-z0-9-]*$");

    public CreateMenuCommand {
        parentId = parentId == null ? 0L : parentId;
        if (parentId < 0) {
            throw new InvalidParameterException("parentId 必须为非负整数");
        }
        name = requireName(name);
        if (type == null || (type != TYPE_DIRECTORY && type != TYPE_MENU && type != TYPE_BUTTON)) {
            throw new InvalidParameterException("type 只接受 1（目录）、2（菜单）或 3（按钮）");
        }
        perms = requirePerms(type, perms);
        path = cleanString(path, 255, "path");
        icon = cleanString(icon, 64, "icon");
        sort = sort == null ? 0 : sort;
        if (sort < 0) {
            throw new InvalidParameterException("sort 必须是非负整数");
        }
        status = status == null ? STATUS_ENABLED : status;
        if (status != STATUS_ENABLED && status != STATUS_DISABLED) {
            throw new InvalidParameterException("status 只接受 0（启用）或 1（禁用）");
        }
    }

    static String requireName(String name) {
        String trimmed = name == null ? "" : name.strip();
        if (trimmed.isEmpty()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (trimmed.codePointCount(0, trimmed.length()) > 64) {
            throw new InvalidParameterException("name 最长 64 个字符");
        }
        return trimmed;
    }

    static String requirePerms(int type, String perms) {
        String trimmed = perms == null ? null : perms.strip();
        if (trimmed != null && trimmed.isEmpty()) {
            trimmed = null;
        }
        if (type == TYPE_DIRECTORY && trimmed != null) {
            throw new InvalidParameterException("目录类型不能设置 perms");
        }
        if (type == TYPE_BUTTON && trimmed == null) {
            throw new InvalidParameterException("按钮类型 perms 不能为空");
        }
        if (trimmed != null) {
            if (trimmed.length() > 128) {
                throw new InvalidParameterException("perms 最长 128 个字符");
            }
            if (!PERM_PATTERN.matcher(trimmed).matches()) {
                throw new InvalidParameterException("perms 须符合三段格式 模块:资源:动作（仅小写字母、数字和连字符，禁用通配符）");
            }
        }
        return trimmed;
    }

    static String cleanString(String val, int maxLen, String fieldName) {
        if (val == null) {
            return null;
        }
        String trimmed = val.strip();
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > maxLen) {
            throw new InvalidParameterException(fieldName + " 最长 " + maxLen + " 个字符");
        }
        return trimmed;
    }
}
