package com.codecodify.crm.core.modules.mail.mailbox.domain.model;

import com.codecodify.crm.core.common.error.InvalidParameterException;

import java.util.Locale;

/**
 * 邮件收发方向枚举。
 */
public enum MailDirection {

    /** 从外部邮箱服务器收取的客户来信。 */
    INBOUND,

    /** 通过本系统人工单封发出的业务去信。 */
    OUTBOUND;

    public static MailDirection fromCode(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidParameterException("邮件方向不能为空");
        }
        return switch (raw.trim().toUpperCase(Locale.ROOT)) {
            case "INBOUND" -> INBOUND;
            case "OUTBOUND" -> OUTBOUND;
            default -> throw new InvalidParameterException("不支持的邮件方向：" + raw);
        };
    }
}
