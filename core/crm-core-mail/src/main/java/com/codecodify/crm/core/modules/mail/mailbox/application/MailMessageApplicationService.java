package com.codecodify.crm.core.modules.mail.mailbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.IncomingMailPayload;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageQuery;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSentReceipt;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailServerSpec;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSyncResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.OutgoingMailPayload;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.SendSingleMailCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailHtmlSanitizerPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailQueryPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailTransportPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAddressPolicy;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailMessage;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailMessageRepository;
import com.codecodify.crm.core.modules.mail.support.audit.MailAuditOperatorResolver;
import com.codecodify.crm.core.modules.mail.support.transaction.MailWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 外贸业务往来邮件收发与同步应用服务：
 * 支持本人收件箱分页、客户 360 邮件列表、询盘关联邮件查询、单封人工发送/回复与 IMAP 增量同步。
 */
@Service
@RequiredArgsConstructor
public class MailMessageApplicationService {

    static final int HOURLY_SEND_LIMIT = 30;
    private static final int MAX_FETCH_PER_SYNC = 50;
    private static final int DETAIL_LIST_LIMIT = 100;

    private final MailAccountRepository accountRepository;
    private final MailMessageRepository messageRepository;
    private final MailQueryPort mailQueries;
    private final MailTransportPort mailTransport;
    private final MailHtmlSanitizerPort htmlSanitizer;
    private final MailAccountAccessHelper accessHelper;
    private final MailCustomerMatcher customerMatcher;
    private final MailAuditOperatorResolver operatorResolver;
    private final MailWriteTransactions writeTransactions;
    private final Clock clock;

    /** 分页查询当前登录用户本人邮箱下的往来邮件。 */
    @Transactional(readOnly = true)
    public MailMessagePageView pageMyMessages(MailMessagePageQuery query) {
        long ownerUserId = accessHelper.requireCurrentUserId();
        MailMessagePageQuery effective = query == null ? MailMessagePageQuery.defaultQuery() : query;
        MailMessagePageView page = mailQueries.pageMessagesByOwner(ownerUserId, effective);
        return new MailMessagePageView(page.total(), customerMatcher.enrichCustomerNames(page.list()));
    }

    /** 读取单封邮件详情（本人查看时自动标记为已读）。 */
    public MailMessageView getMessage(long id) {
        if (id <= 0L) {
            throw new InvalidParameterException("id 必须大于 0");
        }
        long currentUserId = accessHelper.requireCurrentUserId();
        MailMessageView view = mailQueries.getMessageView(id)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_MESSAGE_NOT_FOUND));
        if (view.ownerUserId() != currentUserId) {
            if (view.customerId() != null) {
                customerMatcher.requireReadableCustomer(view.customerId());
            } else if (view.inquiryId() != null) {
                customerMatcher.requireReadableInquiry(view.inquiryId());
            } else {
                throw new AccessDeniedException("无权查看他人的业务邮件");
            }
        } else if (!view.readFlag()) {
            Instant now = clock.instant();
            writeTransactions.required(() -> messageRepository.markMessageRead(id, currentUserId, now));
            view = mailQueries.getMessageView(id).orElse(view);
        }
        return customerMatcher.enrichCustomerNames(List.of(view)).getFirst();
    }

    /** 查询指定客户 360 档案下已匹配的往来邮件列表。 */
    @Transactional(readOnly = true)
    public List<MailMessageView> listByCustomer(long customerId) {
        if (customerId <= 0L) {
            throw new InvalidParameterException("customerId 必须大于 0");
        }
        var customer = customerMatcher.requireReadableCustomer(customerId);
        return mailQueries.listMessagesByCustomer(customerId, DETAIL_LIST_LIMIT).stream()
                .map(view -> view.withCustomerName(customer.name()))
                .toList();
    }

    /** 查询指定询盘关联的往来邮件列表。 */
    @Transactional(readOnly = true)
    public List<MailMessageView> listByInquiry(long inquiryId) {
        if (inquiryId <= 0L) {
            throw new InvalidParameterException("inquiryId 必须大于 0");
        }
        customerMatcher.requireReadableInquiry(inquiryId);
        return customerMatcher.enrichCustomerNames(mailQueries.listMessagesByInquiry(inquiryId, DETAIL_LIST_LIMIT));
    }

    /** 人工单封发送或回复邮件（严禁群发、自动校验撞单保护与小时级发信上限）。 */
    public MailMessageView sendSingleEmail(SendSingleMailCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        long currentUserId = accessHelper.requireCurrentUserId();
        MailAccount account = accessHelper.getOwnedAccount(command.accountId(), currentUserId);
        account.ensureEnabled();

        String plainPassword = accessHelper.decryptPassword(account);
        MailServerSpec serverSpec = accessHelper.buildServerSpec(account, plainPassword);

        String toAddress = MailAddressPolicy.normalizeSingleRecipient(command.toAddress());
        List<String> ccAddresses = MailAddressPolicy.normalizeCcRecipients(command.ccAddresses(), toAddress);
        String subject = MailAddressPolicy.normalizeSubject(command.subject());
        String inReplyTo = MailAddressPolicy.normalizeOptionalHeaderText(command.inReplyTo(), "inReplyTo", 255);

        String normalizedText = normalizeOptionalBody(command.bodyText());
        String rawCombinedHtml = combineHtmlWithSignature(command.bodyHtml(), account.signatureHtml());
        String sanitizedHtml = rawCombinedHtml == null ? null : normalizeOptionalBody(htmlSanitizer.sanitizeHtml(rawCombinedHtml));
        if (normalizedText == null && sanitizedHtml == null) {
            throw new InvalidParameterException("邮件正文不能为空");
        }
        String effectiveText = normalizedText != null ? normalizedText : htmlSanitizer.extractPlainText(sanitizedHtml);

        Instant now = clock.instant();
        long sentInLastHour = messageRepository.countOutboundByOwnerSince(
                currentUserId, now.minus(Duration.ofHours(1)));
        if (sentInLastHour >= HOURLY_SEND_LIMIT) {
            throw new BusinessException(MailErrorCodes.MAIL_RATE_LIMIT_EXCEEDED);
        }

        var targets = customerMatcher.resolveForOutbound(
                currentUserId,
                toAddress,
                command.customerId(),
                command.contactId(),
                command.inquiryId());

        MailSentReceipt receipt = mailTransport.sendSingleEmail(
                serverSpec,
                new OutgoingMailPayload(toAddress, ccAddresses, subject, effectiveText, sanitizedHtml, inReplyTo));
        Instant sentAt = receipt.sentAt() != null ? receipt.sentAt() : clock.instant();

        MailMessage outbound = MailMessage.createOutbound(
                account.persistedId(),
                currentUserId,
                receipt.rfcMessageId(),
                inReplyTo,
                subject,
                account.emailAddress(),
                account.displayName(),
                toAddress,
                ccAddresses,
                effectiveText,
                sanitizedHtml,
                sentAt,
                targets.customerId(),
                targets.contactId(),
                targets.inquiryId());

        long operator = operatorResolver.resolve();
        long messageId = writeTransactions.required(() ->
                messageRepository.createMessage(outbound, operator, sentAt));

        if (targets.customerId() != null) {
            customerMatcher.recordFollowUpSafely(targets.customerId(), sentAt);
        }

        MailMessageView saved = mailQueries.getMessageView(messageId)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_MESSAGE_NOT_FOUND));
        return customerMatcher.enrichCustomerNames(List.of(saved)).getFirst();
    }

    /** 手动触发本人指定邮箱账号的 IMAP 增量收取同步。 */
    public MailSyncResultView syncAccount(long accountId) {
        long currentUserId = accessHelper.requireCurrentUserId();
        MailAccount account = accessHelper.getOwnedAccount(accountId, currentUserId);
        account.ensureEnabled();
        String plainPassword = accessHelper.decryptPassword(account);
        return executeAccountSync(account, plainPassword, currentUserId);
    }

    /** 供后台定时调度器调用：依次同步全部处于启用状态且开启自动同步的邮箱账号。 */
    public List<MailSyncResultView> syncAllEnabledAccounts() {
        List<MailAccount> accounts = accountRepository.findEnabledSyncAccounts();
        List<MailSyncResultView> results = new ArrayList<>(accounts.size());
        for (MailAccount account : accounts) {
            String plainPassword;
            try {
                plainPassword = accessHelper.decryptPassword(account);
            } catch (RuntimeException ex) {
                Instant now = clock.instant();
                writeTransactions.required(() -> accountRepository.updateAccount(
                        account.recordSyncFailure(ex.getMessage(), now), 0L, now));
                results.add(new MailSyncResultView(
                        account.persistedId(), account.emailAddress(), 0, 0, now, ex.getMessage()));
                continue;
            }
            results.add(executeAccountSync(account, plainPassword, 0L));
        }
        return List.copyOf(results);
    }

    private MailSyncResultView executeAccountSync(MailAccount account, String plainPassword, long operator) {
        Instant syncTime = clock.instant();
        long accountId = account.persistedId();
        long sinceUid = account.lastSyncUid() == null ? 0L : account.lastSyncUid();

        List<IncomingMailPayload> fetched;
        try {
            MailServerSpec serverSpec = accessHelper.buildServerSpec(account, plainPassword);
            fetched = mailTransport.fetchNewMessages(serverSpec, sinceUid, MAX_FETCH_PER_SYNC);
        } catch (RuntimeException ex) {
            String errorSummary = ex.getMessage() == null ? "IMAP 同步连接失败" : ex.getMessage();
            writeTransactions.required(() -> accountRepository.updateAccount(
                    account.recordSyncFailure(errorSummary, syncTime), operator, syncTime));
            return new MailSyncResultView(accountId, account.emailAddress(), 0, 0, syncTime, errorSummary);
        }

        int savedCount = 0;
        int matchedCount = 0;
        long maxUid = sinceUid;

        for (IncomingMailPayload payload : fetched) {
            if (payload.uid() > maxUid) {
                maxUid = payload.uid();
            }
            if (messageRepository.existsMessageByAccountAndUid(accountId, payload.uid())) {
                continue;
            }
            String sanitizedHtml = normalizeOptionalBody(htmlSanitizer.sanitizeHtml(payload.rawBodyHtml()));
            String plainText = normalizeOptionalBody(payload.rawBodyText());
            if (plainText == null && sanitizedHtml != null) {
                plainText = normalizeOptionalBody(htmlSanitizer.extractPlainText(sanitizedHtml));
            }

            var match = customerMatcher.matchEmailForSync(payload.fromAddress(), account.ownerUserId());
            Instant messageSentAt = payload.sentAt() != null ? payload.sentAt() : syncTime;
            MailMessage inbound = MailMessage.createInbound(
                    accountId,
                    account.ownerUserId(),
                    payload.uid(),
                    payload.rfcMessageId(),
                    payload.inReplyTo(),
                    payload.subject(),
                    payload.fromAddress(),
                    payload.fromName(),
                    payload.toAddresses(),
                    payload.ccAddresses(),
                    plainText,
                    sanitizedHtml,
                    messageSentAt,
                    match.customerId(),
                    match.contactId());

            boolean inserted = persistInboundIgnoreDuplicate(inbound, operator, syncTime);
            if (inserted) {
                savedCount++;
                if (match.customerId() != null) {
                    matchedCount++;
                    if (match.customerOwnerUserId() == null
                            || Objects.equals(match.customerOwnerUserId(), account.ownerUserId())) {
                        customerMatcher.recordFollowUpSafely(match.customerId(), messageSentAt);
                    }
                }
            }
        }

        long finalMaxUid = maxUid;
        Long nextUid = finalMaxUid > 0L ? finalMaxUid : account.lastSyncUid();
        writeTransactions.required(() -> accountRepository.updateAccount(
                account.recordSyncSuccess(nextUid, syncTime), operator, syncTime));
        return new MailSyncResultView(accountId, account.emailAddress(), savedCount, matchedCount, syncTime, null);
    }

    private boolean persistInboundIgnoreDuplicate(MailMessage inbound, long operator, Instant now) {
        try {
            writeTransactions.required(() -> messageRepository.createMessage(inbound, operator, now));
            return true;
        } catch (DuplicateKeyException _) {
            return false;
        }
    }

    private static String combineHtmlWithSignature(String bodyHtml, String signatureHtml) {
        String normalizedBody = normalizeOptionalBody(bodyHtml);
        String normalizedSig = normalizeOptionalBody(signatureHtml);
        if (normalizedBody == null && normalizedSig == null) {
            return null;
        }
        if (normalizedBody == null) {
            return null;
        }
        if (normalizedSig == null) {
            return normalizedBody;
        }
        return normalizedBody + "<br/><hr/>" + normalizedSig;
    }

    private static String normalizeOptionalBody(String raw) {
        if (raw == null) {
            return null;
        }
        String trimmed = raw.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
