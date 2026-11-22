package com.codecodify.crm.core.modules.activity.api.dto;

import java.util.List;

/**
 * 提醒中心分页结果 DTO。
 */
public record ReminderPageDto(
        long total,
        List<ReminderItemDto> items) {

    public ReminderPageDto {
        items = items == null ? List.of() : List.copyOf(items);
    }
}
