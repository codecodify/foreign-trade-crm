package com.codecodify.crm.core.modules.customer.transfer.application.dto;

/**
 * 客户负责人及团队协作成员只读视图。
 *
 * @param userId          用户 ID
 * @param username        登录账号
 * @param nickname        真实姓名
 * @param deptId          所属部门 ID
 * @param deptName        所属部门名称
 * @param permissionLevel 权限级别：0 负责人、10 读写协作成员、20 只读协作成员
 * @param owner           是否为当前负责人
 */
public record TeamMemberView(
        long userId,
        String username,
        String nickname,
        Long deptId,
        String deptName,
        int permissionLevel,
        boolean owner) {
}
