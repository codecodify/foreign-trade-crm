package com.codecodify.crm.core.modules.customer.api.dto;

import java.time.Instant;

/**
 * 跨模块客户联系人信息（进程内传递保留明文联系方式，HTTP 响应与导出由脱敏机制控制）。
 *
 * @param id             联系人 ID
 * @param customerId     所属客户 ID
 * @param name           联系人姓名
 * @param title          职位，可为空
 * @param email          邮箱，可为空
 * @param mobile         电话，可为空
 * @param whatsapp       WhatsApp 号码，可为空
 * @param primaryContact 是否为主联系人
 * @param remark         备注，可为空
 * @param createTime     创建时间（UTC）
 */
public record ContactDto(
        long id,
        long customerId,
        String name,
        String title,
        String email,
        String mobile,
        String whatsapp,
        boolean primaryContact,
        String remark,
        Instant createTime) {
}
