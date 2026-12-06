package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

/**
 * 新增绑定企业邮箱账号命令。
 */
public record CreateMailAccountCommand(
        String displayName,
        String emailAddress,
        String smtpHost,
        int smtpPort,
        boolean smtpSsl,
        String imapHost,
        int imapPort,
        boolean imapSsl,
        String username,
        String password,
        String signatureHtml,
        boolean enabled,
        boolean syncEnabled) {
}
