package com.codecodify.crm.core.modules.mail.mailbox.domain.repository;

import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 邮箱账号配置领域仓储接口。
 */
public interface MailAccountRepository {

    long createAccount(MailAccount account, long operator, Instant now);

    boolean updateAccount(MailAccount account, long operator, Instant now);

    Optional<MailAccount> findAccountById(long id);

    Optional<MailAccount> lockAccountById(long id);

    Optional<MailAccount> findAccountByOwnerAndEmail(long ownerUserId, String emailAddress);

    List<MailAccount> findEnabledSyncAccounts();

    boolean logicalDeleteAccount(long id, long operator, Instant now);
}
