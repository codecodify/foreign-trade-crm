package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.CreateMailAccountCommand;
import com.codecodify.crm.core.modules.mail.support.web.binding.StrictMailIntegerDeserializer;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 绑定新企业邮箱账号请求。
 */
public record MailAccountCreateRequest(
        @NotBlank(message = "发件显示名称不能为空") String displayName,
        @NotBlank(message = "邮箱地址不能为空") String emailAddress,
        @NotBlank(message = "SMTP 主机不能为空") String smtpHost,
        @NotNull(message = "SMTP 端口不能为空")
        @JsonDeserialize(using = StrictMailIntegerDeserializer.class)
        Integer smtpPort,
        Boolean smtpSsl,
        @NotBlank(message = "IMAP 主机不能为空") String imapHost,
        @NotNull(message = "IMAP 端口不能为空")
        @JsonDeserialize(using = StrictMailIntegerDeserializer.class)
        Integer imapPort,
        Boolean imapSsl,
        @NotBlank(message = "登录用户名不能为空") String username,
        @NotBlank(message = "邮箱密码或授权码不能为空") String password,
        String signatureHtml,
        Boolean enabled,
        Boolean syncEnabled) {

    public CreateMailAccountCommand toCommand() {
        return new CreateMailAccountCommand(
                displayName,
                emailAddress,
                smtpHost,
                smtpPort,
                smtpSsl == null || smtpSsl,
                imapHost,
                imapPort,
                imapSsl == null || imapSsl,
                username,
                password,
                signatureHtml,
                enabled == null || enabled,
                syncEnabled == null || syncEnabled);
    }
}
