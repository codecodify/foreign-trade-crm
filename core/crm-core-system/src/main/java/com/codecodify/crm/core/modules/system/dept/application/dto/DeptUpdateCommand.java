package com.codecodify.crm.core.modules.system.dept.application.dto;

/**
 * 更新部门命令。各字段用 {@link FieldChange} 表达三态：未提供则不修改，
 * 提供 null 则清空（仅可空字段），提供值则赋新值。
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

    /** 可空性属于应用命令契约，HTTP 与直接 Java 调用使用同一规则。 */
    public DeptUpdateCommand {
        validateChange("name", name, false);
        validateChange("parentId", parentId, false);
        validateChange("leaderUserId", leaderUserId, true);
        validateChange("sort", sort, false);
        validateChange("status", status, false);
    }

    /** 校验 FieldChange 非空，且不可空字段不得显式赋 null。 */
    private static void validateChange(String field, FieldChange<?> change, boolean nullable) {
        if (change == null) {
            throw new IllegalArgumentException(field + " 的 FieldChange 不能为空");
        }
        if (change.supplied() && change.value() == null && !nullable) {
            throw new IllegalArgumentException(field + " 不允许为 null");
        }
    }
}
