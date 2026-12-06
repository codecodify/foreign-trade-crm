package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.time.Instant;

/**
 * 单个邮箱账号的 IMAP 同步执行结果。
 */
public record MailSyncResultView(
        long accountId,
        String emailAddress,
        int fetchedCount,
        int matchedCustomerCount,
        Instant syncTime,
        String errorMessage) {
}
