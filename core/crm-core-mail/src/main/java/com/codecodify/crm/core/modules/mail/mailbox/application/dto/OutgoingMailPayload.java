package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.util.List;

/**
 * 邮件传输层单封发信内容。
 */
public record OutgoingMailPayload(
        String toAddress,
        List<String> ccAddresses,
        String subject,
        String bodyText,
        String bodyHtml,
        String inReplyTo) {

    public OutgoingMailPayload {
        ccAddresses = ccAddresses == null ? List.of() : List.copyOf(ccAddresses);
    }
}
