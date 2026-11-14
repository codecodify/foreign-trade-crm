package com.codecodify.crm.core.modules.system.role.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/** 编辑角色命令；编码创建后不可改，name/sort/status 必填，remark 缺省或 null 时清除。 */
public record UpdateRoleCommand(long id, String name, Integer sort, Integer status, String remark) {

    public UpdateRoleCommand {
        if (id <= 0) {
            throw new InvalidParameterException("id 必须为正");
        }
        name = CreateRoleCommand.requireName(name);
        if (sort == null || sort < 0) {
            throw new InvalidParameterException("sort 必须是非负整数");
        }
        if (status == null || (status != 0 && status != 1)) {
            throw new InvalidParameterException("status 只接受 0（启用）或 1（禁用）");
        }
        remark = CreateRoleCommand.requireRemark(remark);
    }
}
