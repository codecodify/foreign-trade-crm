package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

/**
 * 邮件传输层使用的临时服务器连接规格（含已解密的短期密码，仅在内存传输时使用）。
 */
public record MailServerSpec(
        String smtpHost,
        int smtpPort,
        boolean smtpSsl,
        String imapHost,
        int imapPort,
        boolean imapSsl,
        String emailAddress,
        String displayName,
        String username,
        String password) {
}
