package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 编辑菜单命令。 */
public record UpdateMenuCommand(
        long id,
        Long parentId,
        String name,
        Integer type,
        String perms,
        String path,
        String icon,
        Integer sort,
        Integer status) {

    public UpdateMenuCommand {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须为正整数");
        }
        parentId = parentId == null ? 0L : parentId;
        if (parentId < 0) {
            throw new InvalidParameterException("parentId 必须为非负整数");
        }
        name = CreateMenuCommand.requireName(name);
        if (type == null || (type != CreateMenuCommand.TYPE_DIRECTORY
                && type != CreateMenuCommand.TYPE_MENU
                && type != CreateMenuCommand.TYPE_BUTTON)) {
            throw new InvalidParameterException("type 只接受 1（目录）、2（菜单）或 3（按钮）");
        }
        perms = CreateMenuCommand.requirePerms(type, perms);
        path = CreateMenuCommand.cleanString(path, 255, "path");
        icon = CreateMenuCommand.cleanString(icon, 64, "icon");
        if (sort == null || sort < 0) {
            throw new InvalidParameterException("sort 必须是非负整数");
        }
        if (status == null || (status != CreateMenuCommand.STATUS_ENABLED && status != CreateMenuCommand.STATUS_DISABLED)) {
            throw new InvalidParameterException("status 只接受 0（启用）或 1（禁用）");
        }
    }
}
