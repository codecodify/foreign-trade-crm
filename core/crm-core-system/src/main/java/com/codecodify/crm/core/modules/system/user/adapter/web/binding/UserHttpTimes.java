package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import java.time.LocalTime;
import java.time.format.DateTimeParseException;

/** HTTP 班次统一使用 HH:mm 或 HH:mm:ss，精度与 MySQL TIME(0) 一致。 */
public final class UserHttpTimes {

    private UserHttpTimes() {
    }

    /** 解析非空整秒时刻；空白、小数秒和非规范格式均拒绝。 */
    public static LocalTime parseText(String value, String field) {
        if (value != null && value.matches("[0-9]{2}:[0-9]{2}(:[0-9]{2})?")) {
            try {
                return LocalTime.parse(value);
            } catch (DateTimeParseException ignored) {
                // 与格式校验共用受控错误，不回显原始输入。
            }
        }
        throw new IllegalArgumentException(field + " 必须是 HH:mm 或 HH:mm:ss 时刻");
    }
}
