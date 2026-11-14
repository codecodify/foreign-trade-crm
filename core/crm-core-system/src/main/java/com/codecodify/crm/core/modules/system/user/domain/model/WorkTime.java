package com.codecodify.crm.core.modules.system.user.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.modules.system.SystemErrorCodes;

import java.time.LocalTime;

/**
 * 个人工作时间值对象：start/end 同时为空表示跟随全局，同时非空表示个人覆盖；
 * 当前版本不支持跨夜班次，要求 start 严格早于 end 且精确到秒。工作日与时区始终沿用全局配置。
 */
public record WorkTime(LocalTime start, LocalTime end) {

    /** 跟随全局作息的空配置。 */
    public static final WorkTime FOLLOW_GLOBAL = new WorkTime(null, null);

    /** 校验起止成对、整秒精度与先后顺序，禁止 TIME(0) 落库时丢失精度。 */
    public WorkTime {
        if ((start == null) != (end == null)) {
            throw new BusinessException(SystemErrorCodes.USER_WORK_TIME_INVALID);
        }
        if (start != null && (start.getNano() != 0 || end.getNano() != 0 || !start.isBefore(end))) {
            throw new BusinessException(SystemErrorCodes.USER_WORK_TIME_INVALID);
        }
    }

    /** 是否为个人覆盖；false 表示跟随全局。 */
    public boolean overridden() {
        return start != null;
    }

    /** 获取个人上班时间；仅在个人覆盖模式下可调用。 */
    public LocalTime requireStart() {
        return require("start");
    }

    /** 获取个人下班时间；仅在个人覆盖模式下可调用。 */
    public LocalTime requireEnd() {
        return require("end");
    }

    private LocalTime require(String field) {
        if (start == null) {
            throw new IllegalStateException("跟随全局作息，没有个人" + field);
        }
        return "start".equals(field) ? start : end;
    }
}
