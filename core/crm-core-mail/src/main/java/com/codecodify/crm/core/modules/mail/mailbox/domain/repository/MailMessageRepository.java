package com.codecodify.crm.core.modules.mail.mailbox.domain.repository;

import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailMessage;

import java.time.Instant;
import java.util.Optional;

/**
 * 业务往来邮件领域仓储接口。
 */
public interface MailMessageRepository {

    long createMessage(MailMessage message, long operator, Instant now);

    Optional<MailMessage> findMessageById(long id);

    boolean existsMessageByAccountAndUid(long accountId, long messageUid);

    boolean markMessageRead(long id, long operator, Instant now);

    long countOutboundByOwnerSince(long ownerUserId, Instant since);
}
