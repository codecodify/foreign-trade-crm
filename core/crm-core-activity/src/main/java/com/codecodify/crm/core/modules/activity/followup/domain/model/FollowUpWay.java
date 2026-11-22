package com.codecodify.crm.core.modules.activity.followup.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 外贸销售跟进方式枚举：
 * EMAIL（邮件往来）、PHONE（电话沟通）、WHATSAPP（WhatsApp/即时通讯）、
 * MEETING（视频/线上会议）、EXHIBITION（展会/当面拜访）、OTHER（其他）。
 */
public enum FollowUpWay {

    EMAIL,
    PHONE,
    WHATSAPP,
    MEETING,
    EXHIBITION,
    OTHER;

    public static FollowUpWay fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("followUpWay 不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "EMAIL" -> EMAIL;
            case "PHONE" -> PHONE;
            case "WHATSAPP" -> WHATSAPP;
            case "MEETING" -> MEETING;
            case "EXHIBITION" -> EXHIBITION;
            case "OTHER" -> OTHER;
            default -> throw new InvalidParameterException("不支持的跟进方式：" + raw);
        };
    }
}
