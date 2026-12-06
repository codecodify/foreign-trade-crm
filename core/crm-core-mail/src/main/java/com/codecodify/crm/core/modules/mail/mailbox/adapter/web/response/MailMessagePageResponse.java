package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response;

import java.util.List;

/**
 * 业务邮件分页响应。
 */
public record MailMessagePageResponse(long total, List<MailMessageResponse> list) {

    public MailMessagePageResponse {
        list = list == null ? List.of() : List.copyOf(list);
    }
}
