package com.codecodify.crm.core.modules.mail.mailbox.application.port;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageQuery;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;

import java.util.List;
import java.util.Optional;

/**
 * 企业邮箱账号与往来邮件只读查询端口。
 */
public interface MailQueryPort {

    List<MailAccountView> listAccountsByOwner(long ownerUserId);

    Optional<MailAccountView> getAccountView(long id);

    MailMessagePageView pageMessagesByOwner(long ownerUserId, MailMessagePageQuery query);

    List<MailMessageView> listMessagesByCustomer(long customerId, int limit);

    List<MailMessageView> listMessagesByInquiry(long inquiryId, int limit);

    Optional<MailMessageView> getMessageView(long id);
}
