package com.codecodify.crm.core.modules.customer.dedup.application.dto;

/**
 * 主动查重与建档拦截查询条件。
 *
 * @param companyName       拟建档或修改的客户公司名，可为空
 * @param website           公司网址或域名，可为空
 * @param email             联系人邮箱，可为空
 * @param mobile            联系人电话，可为空
 * @param whatsapp          联系人 WhatsApp 号码，可为空
 * @param excludeCustomerId 编辑已有客户或在该客户下维护联系人时需排除的客户 ID，可为空
 * @param excludeContactId  编辑已有联系人时需排除的联系人 ID，可为空
 */
public record DedupCheckQuery(
        String companyName,
        String website,
        String email,
        String mobile,
        String whatsapp,
        Long excludeCustomerId,
        Long excludeContactId) {
}
