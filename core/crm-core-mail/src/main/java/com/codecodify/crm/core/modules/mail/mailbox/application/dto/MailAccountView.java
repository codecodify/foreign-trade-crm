package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.time.Instant;

/**
 * 邮箱账号脱敏只读视图（绝不包含密码或密钥密文）。
 */
public record MailAccountView(
        long id,
        long ownerUserId,
        String displayName,
        String emailAddress,
        String smtpHost,
        int smtpPort,
        boolean smtpSsl,
        String imapHost,
        int imapPort,
        boolean imapSsl,
        String username,
        String signatureHtml,
        boolean enabled,
        boolean syncEnabled,
        Long lastSyncUid,
        Instant lastSyncTime,
        String lastSyncError,
        Instant createTime) {
}
