package com.codecodify.crm.core.modules.system.dept.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;

/**
 * 更新部门命令。各字段使用 {@link FieldChange} 区分“未传（不修改）/ 显式 null（清空可空字段）/ 新值”。
 *
 * @param id           部门 ID
 * @param name         名称变更
 * @param parentId     父部门变更（当前不支持移动）
 * @param leaderUserId 负责人变更
 * @param sort         排序变更
 * @param status       状态变更
 */
public record DeptUpdateCommand(
        long id,
        FieldChange<String> name,
        FieldChange<Long> parentId,
        FieldChange<Long> leaderUserId,
        FieldChange<Integer> sort,
        FieldChange<Integer> status) {

    /** 校验各字段更新规则，HTTP 入口与内部直接调用保持一致。 */
    public DeptUpdateCommand {
        FieldChange.requireNonNull("name", name);
        FieldChange.requireNonNull("parentId", parentId);
        FieldChange.requireNullable("leaderUserId", leaderUserId);
        FieldChange.requireNonNull("sort", sort);
        FieldChange.requireNonNull("status", status);
    }
}
