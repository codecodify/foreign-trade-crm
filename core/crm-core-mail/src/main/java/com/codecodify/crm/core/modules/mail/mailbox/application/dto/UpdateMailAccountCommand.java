package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;

/**
 * 更新企业邮箱账号配置命令（password 留空表示保留原密码）。
 */
public record UpdateMailAccountCommand(
        long id,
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

    public UpdateMailAccountCommand {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
    }
}
