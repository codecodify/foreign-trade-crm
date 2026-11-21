package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 新增客户联系人命令。
 */
public record ContactCreateCommand(
        long customerId,
        String name,
        String title,
        String email,
        String mobile,
        String whatsapp,
        Boolean primaryContact,
        String remark) {

    public ContactCreateCommand {
        if (customerId <= 0) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
    }
}
