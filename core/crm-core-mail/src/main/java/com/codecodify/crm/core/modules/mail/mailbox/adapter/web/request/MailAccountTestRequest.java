package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.TestMailAccountCommand;
import com.codecodify.crm.core.modules.mail.support.web.binding.StrictMailIdDeserializer;
import com.codecodify.crm.core.modules.mail.support.web.binding.StrictMailIntegerDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 测试邮箱 SMTP/IMAP 连通性请求。
 */
public record MailAccountTestRequest(
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long accountId,
        String emailAddress,
        String smtpHost,
        @JsonDeserialize(using = StrictMailIntegerDeserializer.class)
        Integer smtpPort,
        Boolean smtpSsl,
        String imapHost,
        @JsonDeserialize(using = StrictMailIntegerDeserializer.class)
        Integer imapPort,
        Boolean imapSsl,
        String username,
        String password) {

    public TestMailAccountCommand toCommand() {
        return new TestMailAccountCommand(
                accountId,
                emailAddress,
                smtpHost,
                smtpPort,
                smtpSsl,
                imapHost,
                imapPort,
                imapSsl,
                username,
                password);
    }
}
