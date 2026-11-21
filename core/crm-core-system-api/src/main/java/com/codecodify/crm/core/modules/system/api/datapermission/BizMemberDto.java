package com.codecodify.crm.core.modules.system.api.datapermission;

/**
 * 业务协作成员视图传输对象。
 *
 * @param userId          协作员工用户 ID
 * @param permissionLevel 协作权限级别：10 读写，20 只读
 */
public record BizMemberDto(
        long userId,
        int permissionLevel) {

    public static final int READ_WRITE = 10;
    public static final int READ_ONLY = 20;
}
