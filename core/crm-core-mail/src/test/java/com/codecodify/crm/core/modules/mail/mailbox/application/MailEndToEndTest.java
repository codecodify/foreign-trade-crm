package com.codecodify.crm.core.modules.mail.mailbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.customer.api.ContactApi;
import com.codecodify.crm.core.modules.customer.api.CustomerApi;
import com.codecodify.crm.core.modules.customer.api.dto.ContactDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDto;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupCheckQuery;
import com.codecodify.crm.core.modules.customer.api.dto.CustomerDupMatchDto;
import com.codecodify.crm.core.modules.inquiry.api.InquiryApi;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessageView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSyncResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailTestResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.SendSingleMailCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.TestMailAccountCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailQueryPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailDirection;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailMessage;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailServerConfig;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailMessageRepository;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.crypto.AesGcmMailSecretCipher;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.sanitizer.JsoupMailHtmlSanitizer;
import com.codecodify.crm.core.modules.mail.mailbox.infrastructure.transport.JakartaMailTransportAdapter;
import com.codecodify.crm.core.modules.mail.support.audit.MailAuditOperatorResolver;
import com.codecodify.crm.core.modules.mail.support.transaction.MailWriteTransactions;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import com.codecodify.crm.core.modules.system.api.datapermission.ResourcePermissionContext;
import com.codecodify.crm.core.modules.system.api.role.PermissionChecker;
import com.icegreen.greenmail.junit5.GreenMailExtension;
import com.icegreen.greenmail.user.GreenMailUser;
import com.icegreen.greenmail.util.ServerSetup;
import com.icegreen.greenmail.util.ServerSetupTest;
import jakarta.mail.Message;
import jakarta.mail.Session;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeBodyPart;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 基于真实内嵌 GreenMail（SMTP + IMAP）的企业邮箱收发、AES-256-GCM 加密、HTML 净化与防撞单端到端测试。
 */
class MailEndToEndTest {

    private static final Instant NOW = Instant.parse("2026-12-06T12:00:00Z");
    private static final String MASTER_SECRET = "crm-mail-test-master-secret-key-2026";
    private static final String SALES_EMAIL = "sales@example.com";
    private static final String SALES_PASSWORD = "mail-app-password-123";

    @RegisterExtension
    static GreenMailExtension greenMail = new GreenMailExtension(ServerSetup.dynamicPort(ServerSetupTest.SMTP_IMAP));

    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
    private final CurrentUserAccessor currentUserAccessor = mock(CurrentUserAccessor.class);
    private final CustomerApi customerApi = mock(CustomerApi.class);
    private final ContactApi contactApi = mock(ContactApi.class);
    private final InquiryApi inquiryApi = mock(InquiryApi.class);
    private final DataPermissionApi dataPermissionApi = mock(DataPermissionApi.class);
    private final PermissionChecker permissionChecker = mock(PermissionChecker.class);

    private GreenMailUser salesUser;

    private AesGcmMailSecretCipher secretCipher;
    private JsoupMailHtmlSanitizer htmlSanitizer;
    private JakartaMailTransportAdapter transportAdapter;
    private MailAccountApplicationService accountService;
    private MailMessageApplicationService messageService;

    private Map<Long, MailAccount> accountStore;
    private Map<Long, MailMessage> messageStore;
    private Set<String> uidKeys;
    private AtomicLong seq;
    private MailAccountRepository accountRepository;
    private MailMessageRepository messageRepository;

    @BeforeEach
    void setUp() throws Exception {
        greenMail.purgeEmailFromAllMailboxes();
        salesUser = greenMail.setUser(SALES_EMAIL, SALES_EMAIL, SALES_PASSWORD);
        greenMail.setUser("buyer@example.com", "buyer@example.com", "buyer-pass");

        when(currentUserAccessor.getCurrentUser())
                .thenReturn(Optional.of(new LoginUser(9L, 100L, Set.of("SALES"), Set.of(), false)));
        when(customerApi.checkDuplicates(any())).thenReturn(List.of());

        secretCipher = new AesGcmMailSecretCipher(MASTER_SECRET);
        htmlSanitizer = new JsoupMailHtmlSanitizer();
        transportAdapter = new JakartaMailTransportAdapter(clock);

        accountStore = new HashMap<>();
        messageStore = new HashMap<>();
        uidKeys = new HashSet<>();
        seq = new AtomicLong(1000L);

        accountRepository = new InMemoryAccountRepository();
        messageRepository = new InMemoryMessageRepository();
        MailQueryPort mailQueries = new InMemoryMailQueryPort();

        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var writeTransactions = new MailWriteTransactions(tm);
        MailAuditOperatorResolver operatorResolver = () -> 9L;

        var accessHelper = new MailAccountAccessHelper(accountRepository, secretCipher, currentUserAccessor, true);
        var matcher = new MailCustomerMatcher(customerApi, contactApi, inquiryApi, dataPermissionApi, permissionChecker);

        accountService = new MailAccountApplicationService(
                accountRepository,
                mailQueries,
                htmlSanitizer,
                transportAdapter,
                accessHelper,
                operatorResolver,
                writeTransactions,
                clock);

        messageService = new MailMessageApplicationService(
                accountRepository,
                messageRepository,
                mailQueries,
                transportAdapter,
                htmlSanitizer,
                accessHelper,
                matcher,
                operatorResolver,
                writeTransactions,
                clock);
    }

    @Test
    void cipherEncryptsDecryptsAndFailsClosedWithoutValidSecretKey() {
        String encrypted1 = secretCipher.encrypt("secret-token-abc");
        String encrypted2 = secretCipher.encrypt("secret-token-abc");

        assertThat(secretCipher.isConfigured()).isTrue();
        assertThat(encrypted1).startsWith("v1:");
        assertThat(encrypted1).isNotEqualTo(encrypted2);
        assertThat(secretCipher.decrypt(encrypted1)).isEqualTo("secret-token-abc");

        var blankCipher = new AesGcmMailSecretCipher("");
        assertThat(blankCipher.isConfigured()).isFalse();
        assertThatThrownBy(() -> blankCipher.encrypt("abc"))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);

        var shortCipher = new AesGcmMailSecretCipher("too-short-key");
        assertThat(shortCipher.isConfigured()).isFalse();
        assertThatThrownBy(() -> shortCipher.decrypt(encrypted1))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(MailErrorCodes.MAIL_SECRET_KEY_NOT_CONFIGURED);
    }

    @Test
    void testConnectionSucceedsAgainstGreenMailAndBlocksSsrfHosts() {
        int smtpPort = greenMail.getSmtp().getPort();
        int imapPort = greenMail.getImap().getPort();

        MailTestResultView ok = accountService.testConnection(new TestMailAccountCommand(
                null,
                SALES_EMAIL,
                "127.0.0.1",
                smtpPort,
                false,
                "127.0.0.1",
                imapPort,
                false,
                SALES_EMAIL,
                SALES_PASSWORD));
        assertThat(ok.smtpOk()).isTrue();
        assertThat(ok.imapOk()).isTrue();

        MailTestResultView badPassword = accountService.testConnection(new TestMailAccountCommand(
                null,
                SALES_EMAIL,
                "127.0.0.1",
                smtpPort,
                false,
                "127.0.0.1",
                imapPort,
                false,
                SALES_EMAIL,
                "wrong-password"));
        assertThat(badPassword.smtpOk()).isFalse();
        assertThat(badPassword.imapOk()).isFalse();

        // 默认关闭 allow-loopback-hosts 时，阻止本机回环及元数据地址
        PlatformTransactionManager tm = mock(PlatformTransactionManager.class);
        when(tm.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        var strictHelper = new MailAccountAccessHelper(accountRepository, secretCipher, currentUserAccessor, false);
        var strictService = new MailAccountApplicationService(
                accountRepository,
                new InMemoryMailQueryPort(),
                htmlSanitizer,
                transportAdapter,
                strictHelper,
                () -> 9L,
                new MailWriteTransactions(tm),
                clock);

        assertThatThrownBy(() -> strictService.testConnection(new TestMailAccountCommand(
                null, SALES_EMAIL, "127.0.0.1", smtpPort, false,
                "imap.example.com", imapPort, false, SALES_EMAIL, SALES_PASSWORD)))
                .isInstanceOf(InvalidParameterException.class);

        assertThatThrownBy(() -> strictService.testConnection(new TestMailAccountCommand(
                null, SALES_EMAIL, "169.254.169.254", smtpPort, false,
                "imap.example.com", imapPort, false, SALES_EMAIL, SALES_PASSWORD)))
                .isInstanceOf(InvalidParameterException.class);
    }

    @Test
    void sendSingleEmailDeliversOverSmtpAndEnforcesComplianceGuards() throws Exception {
        long accountId = createDefaultAccount();

        CustomerDto myCustomer = new CustomerDto(
                501L, "Acme Hardware GmbH", "https://acme.de", "acme.de", "DE",
                "A", "INQUIRY", "EMAIL", null, 9L, 100L, false, false, null, null, null, NOW);
        when(customerApi.checkDuplicates(eq(new CustomerDupCheckQuery(
                null, null, "buyer@example.com", null, null, null))))
                .thenReturn(List.of(new CustomerDupMatchDto(
                        501L, "Acme Hardware GmbH", "PRIVATE", 9L, "Alice", "Sales", "EMAIL", "bu***@example.com", true)));
        when(customerApi.getCustomer(501L)).thenReturn(Optional.of(myCustomer));
        when(customerApi.getCustomers(Set.of(501L))).thenReturn(List.of(myCustomer));
        when(contactApi.getContactsByCustomerId(501L)).thenReturn(List.of(
                new ContactDto(701L, 501L, "Hans", "Buyer", "buyer@example.com", null, null, true, null, NOW)));

        MailMessageView sent = messageService.sendSingleEmail(new SendSingleMailCommand(
                accountId,
                "buyer@example.com",
                List.of("buyer@example.com"),
                "Quotation Follow-up #Q2026",
                null,
                "<p>Dear Hans, please check our quote.</p><script>evil()</script>",
                null,
                null,
                null,
                null));

        assertThat(sent.direction()).isEqualTo("OUTBOUND");
        assertThat(sent.customerId()).isEqualTo(501L);
        assertThat(sent.customerName()).isEqualTo("Acme Hardware GmbH");
        assertThat(sent.contactId()).isEqualTo(701L);
        assertThat(sent.bodyHtml()).contains("Dear Hans").doesNotContain("<script>");
        verify(customerApi).recordCustomerFollowUp(501L, sent.sentAt());

        assertThat(greenMail.waitForIncomingEmail(3_000, 1)).isTrue();
        MimeMessage[] received = greenMail.getReceivedMessages();
        assertThat(received).hasSize(1);
        assertThat(received[0].getSubject()).isEqualTo("Quotation Follow-up #Q2026");

        // 拒绝逗号多收件人群发
        assertThatThrownBy(() -> messageService.sendSingleEmail(new SendSingleMailCommand(
                accountId, "a@example.com,b@example.com", List.of(), "Bulk", "hi", null, null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(MailErrorCodes.MAIL_RECIPIENT_INVALID);

        // 拒绝向他人私海客户发信撞单
        CustomerDto otherCustomer = new CustomerDto(
                601L, "Blocked Buyer Ltd", "https://blocked.com", "blocked.com", "US",
                "B", "POTENTIAL", "EMAIL", null, 88L, 200L, false, false, null, null, null, NOW);
        when(customerApi.checkDuplicates(eq(new CustomerDupCheckQuery(
                null, null, "rival@blocked.com", null, null, null))))
                .thenReturn(List.of(new CustomerDupMatchDto(
                        601L, "Blocked Buyer Ltd", "PRIVATE", 88L, "Bob", "Dept2", "EMAIL", "ri***@blocked.com", true)));
        when(customerApi.getCustomer(601L)).thenReturn(Optional.of(otherCustomer));
        doThrow(new AccessDeniedException("无权访问"))
                .when(dataPermissionApi)
                .checkReadPermission(
                        eq(new ResourcePermissionContext("customer", 601L, 88L, 200L)),
                        eq("customer:customer:query"));

        assertThatThrownBy(() -> messageService.sendSingleEmail(new SendSingleMailCommand(
                accountId, "rival@blocked.com", List.of(), "Hello", "Test", null, null, null, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(MailErrorCodes.MAIL_CUSTOMER_COLLISION);

        // 校验每小时 30 封单封发送频率上限
        for (int i = 0; i < 29; i++) {
            messageRepository.createMessage(MailMessage.createOutbound(
                    accountId, 9L, null, null, "Sub " + i, SALES_EMAIL, "Alice",
                    "buyer@example.com", List.of(), "hi", null, NOW, 501L, 701L, null), 9L, NOW);
        }
        assertThatThrownBy(() -> messageService.sendSingleEmail(new SendSingleMailCommand(
                accountId, "buyer@example.com", List.of(), "One too many", "Test", null, null, 501L, null, null)))
                .isInstanceOf(BusinessException.class)
                .extracting(ex -> ((BusinessException) ex).getErrorCode())
                .isEqualTo(MailErrorCodes.MAIL_RATE_LIMIT_EXCEEDED);
    }

    @Test
    void syncAccountFetchesInboundSanitizesXssMatchesCustomerAndDeduplicatesUid() throws Exception {
        long accountId = createDefaultAccount();

        CustomerDto myCustomer = new CustomerDto(
                501L, "Acme Hardware GmbH", "https://acme.de", "acme.de", "DE",
                "A", "INQUIRY", "EMAIL", null, 9L, 100L, false, false, null, null, null, NOW);
        when(customerApi.checkDuplicates(eq(new CustomerDupCheckQuery(
                null, null, "buyer@example.com", null, null, null))))
                .thenReturn(List.of(new CustomerDupMatchDto(
                        501L, "Acme Hardware GmbH", "PRIVATE", 9L, "Alice", "Sales", "EMAIL", "bu***@example.com", true)));
        when(customerApi.getCustomer(501L)).thenReturn(Optional.of(myCustomer));
        when(contactApi.getContactsByCustomerId(501L)).thenReturn(List.of(
                new ContactDto(701L, 501L, "Hans", "Buyer", "buyer@example.com", null, null, true, null, NOW)));

        Session session = Session.getInstance(new Properties());
        MimeMessage inbound = new MimeMessage(session);
        inbound.setFrom(new InternetAddress("buyer@example.com", "Hans Buyer", "UTF-8"));
        inbound.setRecipient(Message.RecipientType.TO, new InternetAddress(SALES_EMAIL));
        inbound.setSubject("RFQ for 2000pcs Brass Valves", "UTF-8");
        inbound.setSentDate(Date.from(NOW));
        inbound.setHeader("Message-ID", "<rfq-001@example.com>");

        var multipart = new MimeMultipart("alternative");
        var textPart = new MimeBodyPart();
        textPart.setText("Need CIF Hamburg quote", "UTF-8");
        multipart.addBodyPart(textPart);
        var htmlPart = new MimeBodyPart();
        htmlPart.setContent(
                "<p>Need <strong>CIF Hamburg</strong> quote</p>"
                        + "<img src=\"https://tracker.evil/open.gif\"/>"
                        + "<script>alert('xss')</script>"
                        + "<a href=\"https://acme.de/spec\" onclick=\"steal()\">Spec</a>",
                "text/html; charset=UTF-8");
        multipart.addBodyPart(htmlPart);
        inbound.setContent(multipart);
        inbound.saveChanges();

        salesUser.deliver(inbound);

        MailSyncResultView firstSync = messageService.syncAccount(accountId);
        assertThat(firstSync.errorMessage()).isNull();
        assertThat(firstSync.fetchedCount()).isEqualTo(1);
        assertThat(firstSync.matchedCustomerCount()).isEqualTo(1);

        assertThat(messageStore.values()).hasSize(1);
        MailMessage saved = messageStore.values().iterator().next();
        assertThat(saved.direction()).isEqualTo(MailDirection.INBOUND);
        assertThat(saved.customerId()).isEqualTo(501L);
        assertThat(saved.contactId()).isEqualTo(701L);
        assertThat(saved.bodyHtml())
                .contains("<strong>CIF Hamburg</strong>")
                .contains("rel=\"noopener noreferrer\"")
                .doesNotContain("<script>")
                .doesNotContain("<img")
                .doesNotContain("onclick");
        verify(customerApi).recordCustomerFollowUp(501L, NOW);

        MailAccount updatedAccount = accountStore.get(accountId);
        assertThat(updatedAccount.lastSyncUid()).isNotNull().isPositive();
        assertThat(updatedAccount.lastSyncError()).isNull();

        MailSyncResultView secondSync = messageService.syncAccount(accountId);
        assertThat(secondSync.errorMessage()).isNull();
        assertThat(secondSync.fetchedCount()).isZero();
        assertThat(messageStore).hasSize(1);
    }

    private long createDefaultAccount() {
        var config = new MailServerConfig(
                "127.0.0.1",
                greenMail.getSmtp().getPort(),
                false,
                "127.0.0.1",
                greenMail.getImap().getPort(),
                false);
        MailAccount account = MailAccount.createNew(
                9L,
                "Alice Wang",
                SALES_EMAIL,
                config,
                SALES_EMAIL,
                secretCipher.encrypt(SALES_PASSWORD),
                "<p>Best regards, Alice</p>",
                true,
                true);
        return accountRepository.createAccount(account, 9L, NOW);
    }

    private final class InMemoryAccountRepository implements MailAccountRepository {

        @Override
        public long createAccount(MailAccount account, long operator, Instant now) {
            long id = seq.incrementAndGet();
            accountStore.put(id, new MailAccount(
                    id, account.ownerUserId(), account.displayName(), account.emailAddress(),
                    account.serverConfig(), account.username(), account.encryptedPassword(),
                    account.signatureHtml(), account.enabled(), account.syncEnabled(),
                    account.lastSyncUid(), account.lastSyncTime(), account.lastSyncError(), now));
            return id;
        }

        @Override
        public boolean updateAccount(MailAccount account, long operator, Instant now) {
            if (account.id() == null || !accountStore.containsKey(account.id())) {
                return false;
            }
            accountStore.put(account.id(), account);
            return true;
        }

        @Override
        public Optional<MailAccount> findAccountById(long id) {
            return Optional.ofNullable(accountStore.get(id));
        }

        @Override
        public Optional<MailAccount> lockAccountById(long id) {
            return Optional.ofNullable(accountStore.get(id));
        }

        @Override
        public Optional<MailAccount> findAccountByOwnerAndEmail(long ownerUserId, String emailAddress) {
            return accountStore.values().stream()
                    .filter(a -> a.ownerUserId() == ownerUserId && a.emailAddress().equalsIgnoreCase(emailAddress))
                    .findFirst();
        }

        @Override
        public List<MailAccount> findEnabledSyncAccounts() {
            return accountStore.values().stream()
                    .filter(a -> a.enabled() && a.syncEnabled())
                    .toList();
        }

        @Override
        public boolean logicalDeleteAccount(long id, long operator, Instant now) {
            return accountStore.remove(id) != null;
        }
    }

    private final class InMemoryMessageRepository implements MailMessageRepository {

        @Override
        public long createMessage(MailMessage msg, long operator, Instant now) {
            long id = seq.incrementAndGet();
            messageStore.put(id, new MailMessage(
                    id, msg.accountId(), msg.ownerUserId(), msg.direction(), msg.messageUid(),
                    msg.rfcMessageId(), msg.inReplyTo(), msg.subject(), msg.fromAddress(),
                    msg.fromName(), msg.toAddresses(), msg.ccAddresses(), msg.bodyText(),
                    msg.bodyHtml(), msg.sentAt(), msg.customerId(), msg.contactId(),
                    msg.inquiryId(), msg.readFlag(), now));
            if (msg.messageUid() != null) {
                uidKeys.add(msg.accountId() + ":" + msg.messageUid());
            }
            return id;
        }

        @Override
        public Optional<MailMessage> findMessageById(long id) {
            return Optional.ofNullable(messageStore.get(id));
        }

        @Override
        public boolean existsMessageByAccountAndUid(long accountId, long messageUid) {
            return uidKeys.contains(accountId + ":" + messageUid);
        }

        @Override
        public boolean markMessageRead(long id, long operator, Instant now) {
            return messageStore.containsKey(id);
        }

        @Override
        public long countOutboundByOwnerSince(long ownerUserId, Instant since) {
            return messageStore.values().stream()
                    .filter(m -> m.ownerUserId() == ownerUserId
                            && m.direction() == MailDirection.OUTBOUND
                            && !m.sentAt().isBefore(since))
                    .count();
        }
    }

    private final class InMemoryMailQueryPort implements MailQueryPort {

        @Override
        public List<com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView> listAccountsByOwner(long ownerUserId) {
            return List.of();
        }

        @Override
        public Optional<com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView> getAccountView(long id) {
            return Optional.empty();
        }

        @Override
        public com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageView pageMessagesByOwner(
                long ownerUserId,
                com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageQuery query) {
            return new com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageView(0L, List.of());
        }

        @Override
        public List<MailMessageView> listMessagesByCustomer(long customerId, int limit) {
            return messageStore.values().stream()
                    .filter(m -> Long.valueOf(customerId).equals(m.customerId()))
                    .map(InMemoryMailQueryPort::toView)
                    .toList();
        }

        @Override
        public List<MailMessageView> listMessagesByInquiry(long inquiryId, int limit) {
            return messageStore.values().stream()
                    .filter(m -> Long.valueOf(inquiryId).equals(m.inquiryId()))
                    .map(InMemoryMailQueryPort::toView)
                    .toList();
        }

        @Override
        public Optional<MailMessageView> getMessageView(long id) {
            return Optional.ofNullable(messageStore.get(id)).map(InMemoryMailQueryPort::toView);
        }

        private static MailMessageView toView(MailMessage msg) {
            return new MailMessageView(
                    msg.id(), msg.accountId(), msg.ownerUserId(), msg.direction().name(),
                    msg.messageUid(), msg.rfcMessageId(), msg.inReplyTo(), msg.subject(),
                    msg.fromAddress(), msg.fromName(), msg.toAddresses(), msg.ccAddresses(),
                    msg.bodyText(), msg.bodyHtml(), msg.sentAt(), msg.customerId(), null,
                    msg.contactId(), msg.inquiryId(), msg.readFlag(), msg.createTime());
        }
    }
}
