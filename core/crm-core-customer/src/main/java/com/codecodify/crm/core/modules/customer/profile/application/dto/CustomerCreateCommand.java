package com.codecodify.crm.core.modules.customer.profile.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 新建私海客户命令（可同时附带首位主联系人）。
 */
public record CustomerCreateCommand(
        String name,
        String website,
        String countryCode,
        String level,
        String stage,
        String source,
        String tags,
        Long ownerUserId,
        Instant contactNextTime,
        String remark,
        InitialContact initialContact) {

    public CustomerCreateCommand {
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }

    /** 建档时可选随附的首位主联系人信息。 */
    public record InitialContact(
            String name,
            String title,
            String email,
            String mobile,
            String whatsapp,
            String remark) {

        public InitialContact {
            if (name == null || name.isBlank()) {
                throw new InvalidParameterException("联系人 name 不能为空");
            }
        }
    }
}
