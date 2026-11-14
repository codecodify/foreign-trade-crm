package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import com.codecodify.crm.core.modules.system.support.web.binding.JsonObjectPatchReader;
import com.codecodify.crm.core.modules.system.user.application.dto.UserUpdateCommand;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

/**
 * 将 PUT /update 的原始 JSON 解析为更新命令，区分以下三种情况：
 * 未传字段 = 不修改、显式 null = 清空（仅限可空字段）、非空值 = 更新。
 * 字段可空性与工作时间成对规则由 UserUpdateCommand 校验，本绑定器只负责按类型提取变更字段。
 */
@Component
public class UserUpdateBinder {

    private static final String TIME_FORMAT_LABEL = " HH:mm 字符串";

    /** 将更新请求体绑定为更新命令。 */
    public UserUpdateCommand bind(ObjectNode body) {
        return new UserUpdateCommand(
                JsonObjectPatchReader.requireLong(body, "id"),
                JsonObjectPatchReader.stringChange(body, "nickname"),
                JsonObjectPatchReader.longChange(body, "deptId"),
                JsonObjectPatchReader.stringChange(body, "email"),
                JsonObjectPatchReader.stringChange(body, "mobile"),
                JsonObjectPatchReader.textChange(body, "workStartTime", UserHttpTimes::parseText, TIME_FORMAT_LABEL),
                JsonObjectPatchReader.textChange(body, "workEndTime", UserHttpTimes::parseText, TIME_FORMAT_LABEL),
                JsonObjectPatchReader.stringChange(body, "remark"));
    }
}
