package com.codecodify.crm.core.modules.customer.profile.application.dto;

import java.time.Instant;

/**
 * 客户联系人只读视图（进程内保留明文联系方式，由 Web 响应或导出层脱敏）。
 */
public record ContactView(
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
