package com.codecodify.crm.core.modules.customer.dedup.application.dto;

/**
 * 查重命中的单条客户脱敏摘要。
 *
 * @param customerId         命中的客户 ID
 * @param customerName       命中的客户名称
 * @param ownershipState     归属状态："PRIVATE"（私海）或 "POOL"（公海）
 * @param ownerUserId        当前负责人用户 ID（公海时为 null）
 * @param ownerNickname      当前负责人显示名（公海时为 null）
 * @param deptId             当前负责人所属部门 ID（公海或未分配部门时为 null）
 * @param deptName           当前负责人所属部门名称（公海或未分配部门时为 null）
 * @param matchedDimension   命中的维度："COMPANY_NAME" / "DOMAIN" / "EMAIL" / "PHONE" / "WHATSAPP"
 * @param maskedMatchedValue 脱敏后的匹配值
 */
public record DedupMatchItem(
        long customerId,
        String customerName,
        String ownershipState,
        Long ownerUserId,
        String ownerNickname,
        Long deptId,
        String deptName,
        String matchedDimension,
        String maskedMatchedValue) {

    public static final String STATE_PRIVATE = "PRIVATE";
    public static final String STATE_POOL = "POOL";

    public static final String DIM_COMPANY_NAME = "COMPANY_NAME";
    public static final String DIM_DOMAIN = "DOMAIN";
    public static final String DIM_EMAIL = "EMAIL";
    public static final String DIM_PHONE = "PHONE";
    public static final String DIM_WHATSAPP = "WHATSAPP";

    public boolean inPool() {
        return STATE_POOL.equals(ownershipState);
    }
}
