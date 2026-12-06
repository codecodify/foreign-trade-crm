package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageQuery;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailQueryPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailMessage;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailMessageRepository;
import com.codecodify.crm.core.modules.mail.support.persistence.MailSqlLikes;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 邮箱账号配置与业务往来邮件 MyBatis-Plus 持久化适配器。
 */
@Repository
@RequiredArgsConstructor
public class MailPersistenceAdapter
        implements MailAccountRepository, MailMessageRepository, MailQueryPort {

    private final MailAccountMapper accountMapper;
    private final MailMessageMapper messageMapper;

    @Override
    public long createAccount(MailAccount account, long operator, Instant now) {
        var row = MailAccountPO.fromNew(account, operator, now);
        if (accountMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("保存邮箱账号失败");
        }
        return row.getId();
    }

    @Override
    public boolean updateAccount(MailAccount account, long operator, Instant now) {
        var update = Wrappers.<MailAccountPO>lambdaUpdate()
                .eq(MailAccountPO::getId, account.persistedId())
                .eq(MailAccountPO::getDeletedMillis, 0L)
                .set(MailAccountPO::getDisplayName, account.displayName())
                .set(MailAccountPO::getEmailAddress, account.emailAddress())
                .set(MailAccountPO::getSmtpHost, account.serverConfig().smtpHost())
                .set(MailAccountPO::getSmtpPort, account.serverConfig().smtpPort())
                .set(MailAccountPO::getSmtpSsl, account.serverConfig().smtpSsl())
                .set(MailAccountPO::getImapHost, account.serverConfig().imapHost())
                .set(MailAccountPO::getImapPort, account.serverConfig().imapPort())
                .set(MailAccountPO::getImapSsl, account.serverConfig().imapSsl())
                .set(MailAccountPO::getUsername, account.username())
                .set(MailAccountPO::getEncryptedPassword, account.encryptedPassword())
                .set(MailAccountPO::getSignatureHtml, account.signatureHtml())
                .set(MailAccountPO::getEnabled, account.enabled())
                .set(MailAccountPO::getSyncEnabled, account.syncEnabled())
                .set(MailAccountPO::getLastSyncUid, account.lastSyncUid())
                .set(MailAccountPO::getLastSyncTime, account.lastSyncTime())
                .set(MailAccountPO::getLastSyncError, account.lastSyncError())
                .set(MailAccountPO::getUpdater, operator)
                .set(MailAccountPO::getUpdateTime, now);
        return accountMapper.update(null, update) == 1;
    }

    @Override
    public Optional<MailAccount> findAccountById(long id) {
        return Optional.ofNullable(accountMapper.selectRawById(id)).map(MailAccountPO::toDomain);
    }

    @Override
    public Optional<MailAccount> lockAccountById(long id) {
        return Optional.ofNullable(accountMapper.selectByIdForUpdate(id)).map(MailAccountPO::toDomain);
    }

    @Override
    public Optional<MailAccount> findAccountByOwnerAndEmail(long ownerUserId, String emailAddress) {
        return Optional.ofNullable(accountMapper.selectByOwnerAndEmail(ownerUserId, emailAddress))
                .map(MailAccountPO::toDomain);
    }

    @Override
    public List<MailAccount> findEnabledSyncAccounts() {
        return accountMapper.selectEnabledSyncAccounts().stream()
                .map(MailAccountPO::toDomain)
                .toList();
    }

    @Override
    public boolean logicalDeleteAccount(long id, long operator, Instant now) {
        return accountMapper.logicalDeleteWithAudit(id, operator, now, now.toEpochMilli()) == 1;
    }

    @Override
    public long createMessage(MailMessage message, long operator, Instant now) {
        var row = MailMessagePO.fromNew(message, operator, now);
        if (messageMapper.insert(row) != 1 || row.getId() == null) {
            throw new IllegalStateException("保存往来邮件失败");
        }
        return row.getId();
    }

    @Override
    public Optional<MailMessage> findMessageById(long id) {
        return Optional.ofNullable(messageMapper.selectRawById(id)).map(MailMessagePO::toDomain);
    }

    @Override
    public boolean existsMessageByAccountAndUid(long accountId, long messageUid) {
        return messageMapper.countByAccountAndUid(accountId, messageUid) > 0L;
    }

    @Override
    public boolean markMessageRead(long id, long operator, Instant now) {
        return messageMapper.markReadById(id, operator, now) > 0;
    }

    @Override
    public long countOutboundByOwnerSince(long ownerUserId, Instant since) {
        return messageMapper.countOutboundSince(ownerUserId, since);
    }

    @Override
    public List<MailAccountView> listAccountsByOwner(long ownerUserId) {
        return accountMapper.selectByOwnerUserId(ownerUserId).stream()
                .map(MailAccountPO::toView)
                .toList();
    }

    @Override
    public Optional<MailAccountView> getAccountView(long id) {
        return Optional.ofNullable(accountMapper.selectRawById(id)).map(MailAccountPO::toView);
    }

    @Override
    public MailMessagePageView pageMessagesByOwner(long ownerUserId, MailMessagePageQuery query) {
        MailMessagePageQuery effective = query == null ? MailMessagePageQuery.defaultQuery() : query;
        LambdaQueryWrapper<MailMessagePO> condition = Wrappers.<MailMessagePO>lambdaQuery()
                .eq(MailMessagePO::getOwnerUserId, ownerUserId);
        if (effective.accountId() != null) {
            condition.eq(MailMessagePO::getAccountId, effective.accountId());
        }
        if (effective.direction() != null) {
            condition.eq(MailMessagePO::getDirection, effective.direction());
        }
        String pattern = MailSqlLikes.containsPattern(effective.keyword());
        if (pattern != null) {
            condition.and(nested -> nested
                    .apply("subject LIKE {0}", pattern)
                    .or().apply("from_address LIKE {0}", pattern)
                    .or().apply("to_addresses LIKE {0}", pattern)
                    .or().apply("from_name LIKE {0}", pattern));
        }
        condition.orderByDesc(MailMessagePO::getSentAt).orderByDesc(MailMessagePO::getId);

        Page<MailMessagePO> result = messageMapper.selectPage(
                Page.of(effective.pageNo(), effective.pageSize()), condition);
        List<MailMessageView> items = result.getRecords().stream()
                .map(MailMessagePO::toView)
                .toList();
        return new MailMessagePageView(result.getTotal(), items);
    }

    @Override
    public List<MailMessageView> listMessagesByCustomer(long customerId, int limit) {
        int safeLimit = Math.clamp(limit, 1, 200);
        return messageMapper.selectByCustomerId(customerId, safeLimit).stream()
                .map(MailMessagePO::toView)
                .toList();
    }

    @Override
    public List<MailMessageView> listMessagesByInquiry(long inquiryId, int limit) {
        int safeLimit = Math.clamp(limit, 1, 200);
        return messageMapper.selectByInquiryId(inquiryId, safeLimit).stream()
                .map(MailMessagePO::toView)
                .toList();
    }

    @Override
    public Optional<MailMessageView> getMessageView(long id) {
        return Optional.ofNullable(messageMapper.selectRawById(id)).map(MailMessagePO::toView);
    }
}
