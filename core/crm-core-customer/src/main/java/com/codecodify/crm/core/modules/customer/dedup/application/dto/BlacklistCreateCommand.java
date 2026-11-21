package com.codecodify.crm.core.modules.customer.dedup.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 新增建档黑名单条目命令。
 */
public record BlacklistCreateCommand(
        int matchType,
        String matchValue,
        String reason,
        Integer status) {

    public BlacklistCreateCommand {
        if (matchValue == null || matchValue.isBlank()) {
            throw new InvalidParameterException("matchValue 不能为空");
        }
    }
}
