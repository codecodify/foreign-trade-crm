package com.codecodify.crm.core.modules.system.datapermission.application.dto;

/**
 * 业务记录协作成员内部传输视图。
 *
 * @param userId          协作员工 ID
 * @param permissionLevel 协作权限级别：10 读写，20 只读
 */
public record BizMemberItem(long userId, int permissionLevel) {

    /** 读写协作权限级别。 */
    public static final int READ_WRITE = 10;

    /** 只读协作权限级别。 */
    public static final int READ_ONLY = 20;
}
