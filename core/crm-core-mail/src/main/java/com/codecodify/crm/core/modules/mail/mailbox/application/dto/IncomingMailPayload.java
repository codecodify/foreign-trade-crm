package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.time.Instant;

/**
 * 从 IMAP 服务器拉取到的原始单封收件摘要（尚待应用层执行 HTML 净化与客户匹配）。
 */
public record IncomingMailPayload(
        long uid,
        String rfcMessageId,
        String inReplyTo,
        String subject,
        String fromAddress,
        String fromName,
        String toAddresses,
        String ccAddresses,
        String rawBodyText,
        String rawBodyHtml,
        Instant sentAt) {
}
