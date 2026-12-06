package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailTestResultView;

/**
 * 邮箱 SMTP/IMAP 连接测试结果响应。
 */
public record MailTestResultResponse(boolean smtpOk, boolean imapOk, String message) {

    public static MailTestResultResponse from(MailTestResultView view) {
        return new MailTestResultResponse(view.smtpOk(), view.imapOk(), view.message());
    }
}
