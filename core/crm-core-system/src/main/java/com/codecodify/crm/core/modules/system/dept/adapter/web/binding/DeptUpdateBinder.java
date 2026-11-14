package com.codecodify.crm.core.modules.system.dept.adapter.web.binding;

import com.codecodify.crm.core.modules.system.dept.application.dto.DeptUpdateCommand;
import com.codecodify.crm.core.modules.system.support.web.binding.JsonObjectPatchReader;
import org.springframework.stereotype.Component;
import tools.jackson.databind.node.ObjectNode;

/**
 * 将 PUT /update 的原始 JSON 解析为更新命令，区分以下三种情况：
 * 未传字段 = 不修改、显式 null = 清空（仅限可空字段）、非空值 = 更新。
 * 不可空字段传入 null 会在构造 DeptUpdateCommand 时被拒绝。
 */
@Component
public class DeptUpdateBinder {

    /** 将更新请求体绑定为更新命令。 */
    public DeptUpdateCommand bind(ObjectNode body) {
        return new DeptUpdateCommand(
                JsonObjectPatchReader.requireLong(body, "id"),
                JsonObjectPatchReader.stringChange(body, "name"),
                JsonObjectPatchReader.longChange(body, "parentId"),
                JsonObjectPatchReader.longChange(body, "leaderUserId"),
                JsonObjectPatchReader.intChange(body, "sort"),
                JsonObjectPatchReader.intChange(body, "status"));
    }
}
