package com.codecodify.crm.core.modules.system.api.datapermission;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 业务协作成员添加命令。
 *
 * @param bizType         业务类型，如 customer / opportunity / order
 * @param bizId           业务记录 ID
 * @param userId          协作员工用户 ID
 * @param permissionLevel 协作权限级别：10 读写，20 只读
 */
public record BizMemberAddCommand(
        String bizType,
        long bizId,
        long userId,
        int permissionLevel) {

    public static final int READ_WRITE = 10;
    public static final int READ_ONLY = 20;

    public BizMemberAddCommand {
        if (bizType == null || bizType.isBlank()) {
            throw new InvalidParameterException("bizType 不能为空");
        }
        String trimmed = bizType.strip();
        if (trimmed.length() > 32) {
            throw new InvalidParameterException("bizType 最长 32 个字符");
        }
        bizType = trimmed;
        if (bizId <= 0) {
            throw new InvalidParameterException("bizId 必须为正整数");
        }
        if (userId <= 0) {
            throw new InvalidParameterException("userId 必须为正整数");
        }
        if (permissionLevel != READ_WRITE && permissionLevel != READ_ONLY) {
            throw new InvalidParameterException("permissionLevel 只接受 10（读写）或 20（只读）");
        }
    }
}
