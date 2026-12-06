package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailDirection;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailMessage;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 业务往来邮件持久化对象，对应表 {@code crm_mail_message}。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_mail_message")
public class MailMessagePO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long accountId;
    private Long ownerUserId;
    private String direction;
    private Long messageUid;
    private String rfcMessageId;
    private String inReplyTo;
    private String subject;
    private String fromAddress;
    private String fromName;
    private String toAddresses;
    private String ccAddresses;
    private String bodyText;
    private String bodyHtml;
    private Instant sentAt;
    private Long customerId;
    private Long contactId;
    private Long inquiryId;
    private Boolean readFlag;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static MailMessagePO fromNew(MailMessage msg, long operator, Instant now) {
        var po = new MailMessagePO();
        po.setAccountId(msg.accountId());
        po.setOwnerUserId(msg.ownerUserId());
        po.setDirection(msg.direction().name());
        po.setMessageUid(msg.messageUid());
        po.setRfcMessageId(msg.rfcMessageId());
        po.setInReplyTo(msg.inReplyTo());
        po.setSubject(msg.subject());
        po.setFromAddress(msg.fromAddress());
        po.setFromName(msg.fromName());
        po.setToAddresses(msg.toAddresses());
        po.setCcAddresses(msg.ccAddresses());
        po.setBodyText(msg.bodyText());
        po.setBodyHtml(msg.bodyHtml());
        po.setSentAt(msg.sentAt());
        po.setCustomerId(msg.customerId());
        po.setContactId(msg.contactId());
        po.setInquiryId(msg.inquiryId());
        po.setReadFlag(msg.readFlag());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    MailMessage toDomain() {
        return new MailMessage(
                id,
                accountId == null ? 0L : accountId,
                ownerUserId == null ? 0L : ownerUserId,
                MailDirection.fromCode(direction),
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
                contactId,
                inquiryId,
                Boolean.TRUE.equals(readFlag),
                createTime);
    }

    MailMessageView toView() {
        return new MailMessageView(
                id,
                accountId == null ? 0L : accountId,
                ownerUserId == null ? 0L : ownerUserId,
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
                null,
                contactId,
                inquiryId,
                Boolean.TRUE.equals(readFlag),
                createTime);
    }
}
