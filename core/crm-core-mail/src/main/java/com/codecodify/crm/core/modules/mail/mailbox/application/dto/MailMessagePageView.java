package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.util.List;

/**
 * 业务邮件分页查询结果视图。
 */
public record MailMessagePageView(long total, List<MailMessageView> list) {

    public MailMessagePageView {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
