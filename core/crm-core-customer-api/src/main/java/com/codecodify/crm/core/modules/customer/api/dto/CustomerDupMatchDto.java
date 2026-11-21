package com.codecodify.crm.core.modules.customer.api.dto;

/**
 * 跨模块客户查重命中条目摘要（匹配值已做强制脱敏保护）。
 *
 * @param customerId         命中的客户 ID
 * @param customerName       命中的客户名称
 * @param ownershipState     归属状态："PRIVATE"（私海）或 "POOL"（公海）
 * @param ownerUserId        当前负责人用户 ID（公海时为 null）
 * @param ownerNickname      当前负责人显示名（公海时为 null）
 * @param deptName           当前负责人所属部门名称（公海或未分配部门时为 null）
 * @param matchedDimension   命中的维度："COMPANY_NAME" / "DOMAIN" / "EMAIL" / "PHONE" / "WHATSAPP"
 * @param maskedMatchedValue 脱敏后的匹配值
 * @param exact              true 表示精确命中，false 表示模糊相似命中
 */
public record CustomerDupMatchDto(
        long customerId,
        String customerName,
        String ownershipState,
        Long ownerUserId,
        String ownerNickname,
        String deptName,
        String matchedDimension,
        String maskedMatchedValue,
        boolean exact) {
}
