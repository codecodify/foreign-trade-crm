package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

/**
 * 测试邮箱服务器连通性命令（可传入已有 accountId 复用已存凭据，或传入临时连接参数）。
 */
public record TestMailAccountCommand(
        Long accountId,
        String emailAddress,
        String smtpHost,
        Integer smtpPort,
        Boolean smtpSsl,
        String imapHost,
        Integer imapPort,
        Boolean imapSsl,
        String username,
        String password) {
}
