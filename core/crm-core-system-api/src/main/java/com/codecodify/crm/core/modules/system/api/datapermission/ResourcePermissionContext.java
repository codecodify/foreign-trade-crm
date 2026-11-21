package com.codecodify.crm.core.modules.system.api.datapermission;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 资源权限上下文，由业务模块查库后组装传入，禁止直接信任前端请求传参。
 *
 * @param bizType     业务类型，如 customer / opportunity / order
 * @param bizId       业务记录 ID
 * @param ownerUserId 记录负责人用户 ID（null 表示公海或未分配）
 * @param deptId      记录所属部门 ID（null 表示无归属部门）
 */
public record ResourcePermissionContext(
        String bizType,
        long bizId,
        Long ownerUserId,
        Long deptId) {

    public ResourcePermissionContext {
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
    }
}
