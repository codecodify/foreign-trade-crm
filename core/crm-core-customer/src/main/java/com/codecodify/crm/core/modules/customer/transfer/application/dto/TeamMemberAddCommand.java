package com.codecodify.crm.core.modules.customer.transfer.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 添加或更新客户团队协作成员命令。
 *
 * @param customerId      客户 ID
 * @param userId          目标协作成员用户 ID
 * @param permissionLevel 协作权限级别：10 读写、20 只读
 */
public record TeamMemberAddCommand(
        long customerId,
        long userId,
        int permissionLevel) {

    public static final int LEVEL_READ_WRITE = 10;
    public static final int LEVEL_READ_ONLY = 20;

    public TeamMemberAddCommand {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须为正整数");
        }
        if (userId <= 0L) {
            throw new InvalidParameterException("userId 必须为正整数");
        }
        if (permissionLevel != LEVEL_READ_WRITE && permissionLevel != LEVEL_READ_ONLY) {
            throw new InvalidParameterException("permissionLevel 仅支持 10（读写）或 20（只读）");
        }
    }
}
