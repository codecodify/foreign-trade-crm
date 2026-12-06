package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView;

import java.time.Instant;

/**
 * 邮箱账号脱敏响应（不含任何密码或授权码信息）。
 */
public record MailAccountResponse(
        String id,
        String ownerUserId,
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
        String lastSyncUid,
        Instant lastSyncTime,
        String lastSyncError,
        Instant createTime) {

    public static MailAccountResponse from(MailAccountView view) {
        return new MailAccountResponse(
                Long.toString(view.id()),
                Long.toString(view.ownerUserId()),
                view.displayName(),
                view.emailAddress(),
                view.smtpHost(),
                view.smtpPort(),
                view.smtpSsl(),
                view.imapHost(),
                view.imapPort(),
                view.imapSsl(),
                view.username(),
                view.signatureHtml(),
                view.enabled(),
                view.syncEnabled(),
                view.lastSyncUid() == null ? null : Long.toString(view.lastSyncUid()),
                view.lastSyncTime(),
                view.lastSyncError(),
                view.createTime());
    }
}
