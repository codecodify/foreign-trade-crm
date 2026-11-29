package com.codecodify.crm.core.modules.customer.api.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.time.Instant;

/**
 * 由线索转化为私海客户及可选主联系人的跨模块创建参数。
 */
public record CustomerCreateFromLeadDto(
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
        InitialContactDto initialContact) {

    public CustomerCreateFromLeadDto {
        if (name == null || name.isBlank()) {
            throw new InvalidParameterException("name 不能为空");
        }
        if (ownerUserId != null && ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
    }

    /** 转化客户时可选随附的首位主联系人信息。 */
    public record InitialContactDto(
            String name,
            String title,
            String email,
            String mobile,
            String whatsapp,
            String remark) {

        public InitialContactDto {
            if (name == null || name.isBlank()) {
                throw new InvalidParameterException("联系人 name 不能为空");
            }
        }
    }
}
