package com.codecodify.crm.core.modules.system.user.application.dto;

import com.codecodify.crm.core.common.change.FieldChange;
import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.LocalTime;

/**
 * 更新用户基本资料命令。各字段使用 {@link FieldChange} 区分“未传（不修改）/ 显式 null（清空可空字段）/ 新值”。
 * 密码与登录账号不在本更新范围内。
 * 个人工作时间的两个 FieldChange 必须同时传入或同时不传，且值要么同时为 null、要么同时非 null。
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

    /** 校验各字段更新规则，HTTP 入口与内部直接调用保持一致。 */
    public UserUpdateCommand {
        FieldChange.requireNonNull("nickname", nickname);
        FieldChange.requireNullable("deptId", deptId);
        FieldChange.requireNullable("email", email);
        FieldChange.requireNullable("mobile", mobile);
        FieldChange.requireNullable("workStartTime", workStartTime);
        FieldChange.requireNullable("workEndTime", workEndTime);
        FieldChange.requireNullable("remark", remark);
        // 个人工作时间成对出现：要么整体不修改，要么整体跟随全局或整体覆盖。
        if (workStartTime.supplied() != workEndTime.supplied()
                || (workStartTime.supplied() && (workStartTime.value() == null) != (workEndTime.value() == null))) {
            throw new InvalidParameterException("workStartTime 与 workEndTime 必须成对提供或同时不提供");
        }
    }
}
