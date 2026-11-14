package com.codecodify.crm.core.modules.system.user.adapter.web.binding;

import com.codecodify.crm.core.common.error.InvalidParameterException;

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
                // 统一返回格式错误提示，不把原始输入拼进报错信息。
            }
        }
        throw new InvalidParameterException(field + " 必须是 HH:mm 或 HH:mm:ss 时刻");
    }
}
