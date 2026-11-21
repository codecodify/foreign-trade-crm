package com.codecodify.crm.core.modules.customer.api.dto;

/**
 * 跨模块客户查重查询参数。
 *
 * @param companyName       客户公司名称，可为空
 * @param website           公司网址或域名，可为空
 * @param email             联系人邮箱，可为空
 * @param mobile            联系人电话，可为空
 * @param whatsapp          联系人 WhatsApp 号码，可为空
 * @param excludeCustomerId 查重时需排除的客户 ID（如编辑已有客户时排除自身），可为空
 */
public record CustomerDupCheckQuery(
        String companyName,
        String website,
        String email,
        String mobile,
        String whatsapp,
        Long excludeCustomerId) {
}
