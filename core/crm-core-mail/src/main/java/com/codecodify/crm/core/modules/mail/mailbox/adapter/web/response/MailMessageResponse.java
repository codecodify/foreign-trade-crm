package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.response;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;

import java.time.Instant;

/**
 * 业务往来邮件详情响应。
 */
public record MailMessageResponse(
        String id,
        String accountId,
        String ownerUserId,
        String direction,
        String messageUid,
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
        String customerId,
        String customerName,
        String contactId,
        String inquiryId,
        boolean readFlag,
        Instant createTime) {

    public static MailMessageResponse from(MailMessageView view) {
        return new MailMessageResponse(
                Long.toString(view.id()),
                Long.toString(view.accountId()),
                Long.toString(view.ownerUserId()),
                view.direction(),
                view.messageUid() == null ? null : Long.toString(view.messageUid()),
                view.rfcMessageId(),
                view.inReplyTo(),
                view.subject(),
                view.fromAddress(),
                view.fromName(),
                view.toAddresses(),
                view.ccAddresses(),
                view.bodyText(),
                view.bodyHtml(),
                view.sentAt(),
                view.customerId() == null ? null : Long.toString(view.customerId()),
                view.customerName(),
                view.contactId() == null ? null : Long.toString(view.contactId()),
                view.inquiryId() == null ? null : Long.toString(view.inquiryId()),
                view.readFlag(),
                view.createTime());
    }
}
