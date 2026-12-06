package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.time.Instant;

/**
 * SMTP 发送完成回执。
 */
public record MailSentReceipt(String rfcMessageId, Instant sentAt) {
}
