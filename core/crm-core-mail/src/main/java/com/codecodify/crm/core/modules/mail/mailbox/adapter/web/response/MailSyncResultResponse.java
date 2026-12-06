package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSyncResultView;

import java.time.Instant;

/**
 * 邮箱 IMAP 同步结果响应。
 */
public record MailSyncResultResponse(
        String accountId,
        String emailAddress,
        int fetchedCount,
        int matchedCustomerCount,
        Instant syncTime,
        String errorMessage) {

    public static MailSyncResultResponse from(MailSyncResultView view) {
        return new MailSyncResultResponse(
                Long.toString(view.accountId()),
                view.emailAddress(),
                view.fetchedCount(),
                view.matchedCustomerCount(),
                view.syncTime(),
                view.errorMessage());
    }
}
