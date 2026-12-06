package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import java.time.Instant;

/**
 * 业务往来邮件只读视图。
 */
public record MailMessageView(
        long id,
        long accountId,
        long ownerUserId,
        String direction,
        Long messageUid,
        String rfcMessageId,
        String inReplyTo,
        String subject,
        String fromAddress,
        String fromName,
        String toAddresses,
        String ccAddresses,
        String bodyText,
        String bodyHtml,
        Instant sentAt,
        Long customerId,
        String customerName,
        Long contactId,
        Long inquiryId,
        boolean readFlag,
        Instant createTime) {

    public MailMessageView withCustomerName(String resolvedCustomerName) {
        return new MailMessageView(
                id,
                accountId,
                ownerUserId,
                direction,
                messageUid,
                rfcMessageId,
                inReplyTo,
                subject,
                fromAddress,
                fromName,
                toAddresses,
                ccAddresses,
                bodyText,
                bodyHtml,
                sentAt,
                customerId,
                resolvedCustomerName,
                contactId,
                inquiryId,
                readFlag,
                createTime);
    }
}
