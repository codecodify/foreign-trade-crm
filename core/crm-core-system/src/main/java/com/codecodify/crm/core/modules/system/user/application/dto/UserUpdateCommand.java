package com.codecodify.crm.core.modules.system.user.application.dto;

import java.time.LocalTime;

/**
 * 更新用户基本资料命令。各字段用 {@link FieldChange} 表达三态：未提供则不修改，
 * 提供 null 则清空（仅可空字段），提供值则赋新值。密码与 username 不在资料更新字段内。
 * 个人工作时间两个 FieldChange 必须同时提供或同时缺失，且值须同时为 null 或同时非 null。
 *
 * @param id            用户 ID
 * @param nickname      显示名变更
 * @param deptId        所属部门变更；显式 null 表示清空为未分配
 * @param email         工作邮箱变更
 * @param mobile        手机号变更
 * @param workStartTime 个人上班时间变更
 * @param workEndTime   个人下班时间变更
 * @param remark        备注变更
 */
public record UserUpdateCommand(
        long id,
        FieldChange<String> nickname,
        FieldChange<Long> deptId,
        FieldChange<String> email,
        FieldChange<String> mobile,
        FieldChange<LocalTime> workStartTime,
        FieldChange<LocalTime> workEndTime,
        FieldChange<String> remark) {

    /** 可空性属于应用命令契约，HTTP 与直接 Java 调用使用同一规则。 */
    public UserUpdateCommand {
        validateChange("nickname", nickname, false);
        validateChange("deptId", deptId, true);
        validateChange("email", email, true);
        validateChange("mobile", mobile, true);
        validateChange("workStartTime", workStartTime, true);
        validateChange("workEndTime", workEndTime, true);
        validateChange("remark", remark, true);
        boolean bothAbsent = !workStartTime.supplied() && !workEndTime.supplied();
        boolean bothSupplied = workStartTime.supplied() && workEndTime.supplied();
        boolean bothNull = workStartTime.value() == null && workEndTime.value() == null;
        boolean bothPresent = workStartTime.value() != null && workEndTime.value() != null;
        // 个人工作时间成对出现：要么整体不修改，要么整体跟随全局或整体覆盖。
        if (!bothAbsent && !(bothSupplied && (bothNull || bothPresent))) {
            throw new IllegalArgumentException("workStartTime 与 workEndTime 必须成对提供或同时不提供");
        }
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
