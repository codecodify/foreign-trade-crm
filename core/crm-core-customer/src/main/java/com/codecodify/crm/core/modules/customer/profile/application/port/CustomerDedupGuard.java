package com.codecodify.crm.core.modules.customer.profile.application.port;

/**
 * 客户与联系人建档/编辑前置查重与黑名单拦截端口。
 * 由 dedup 子域实现，使 profile 子域在不直接耦合 dedup 实现类的前提下完成防撞单与黑名单校验。
 */
public interface CustomerDedupGuard {

    /** 客户建档（含可选首位主联系人）前置黑名单与精确查重校验。 */
    void validateBeforeCustomerCreate(
            String companyName,
            String website,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp);

    /** 客户资料更新前置黑名单与精确查重校验（排除当前客户自身）。 */
    void validateBeforeCustomerUpdate(
            long customerId,
            String companyName,
            String website);

    /** 联系人新增或编辑前置黑名单与精确查重校验（企业域名维度排除所属客户自身，联系方式维度排除当前联系人自身）。 */
    void validateBeforeContactWrite(
            long customerId,
            Long excludeContactId,
            String email,
            String mobile,
            String whatsapp);

    /** CSV 批量导入预览阶段查重提示：检查是否命中黑名单、精确重复或模糊相似客户。 */
    default PreviewDuplicateOutcome previewDuplicatesBeforeCustomerCreate(
            String companyName,
            String website,
            String contactEmail,
            String contactMobile,
            String contactWhatsapp) {
        return PreviewDuplicateOutcome.NONE;
    }

    /** 导入预览查重结论（blocked=true 表示正式导入时将被拦截）。 */
    record PreviewDuplicateOutcome(boolean blocked, String message) {
        public static final PreviewDuplicateOutcome NONE = new PreviewDuplicateOutcome(false, null);
    }
}
