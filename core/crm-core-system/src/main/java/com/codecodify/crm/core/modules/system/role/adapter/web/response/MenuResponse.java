package com.codecodify.crm.core.modules.system.role.adapter.web.response;

import com.codecodify.crm.core.modules.system.role.application.dto.MenuView;
import com.codecodify.crm.core.modules.system.support.web.binding.HttpIds;

/** 菜单响应，ID 使用十进制字符串；perms 对目录为空，禁用行保留。 */
public record MenuResponse(String id, String parentId, String name, int type, String perms, int sort, int status) {

    public static MenuResponse from(MenuView menu) {
        return new MenuResponse(HttpIds.format(menu.id()), HttpIds.format(menu.parentId()), menu.name(),
                menu.type(), menu.perms(), menu.sort(), menu.status());
    }
}
