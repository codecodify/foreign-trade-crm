package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

/**
 * SMTP 与 IMAP 连接测试结果。
 */
public record MailTestResultView(boolean smtpOk, boolean imapOk, String message) {
}
