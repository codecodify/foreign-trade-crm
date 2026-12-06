package com.codecodify.crm.core.modules.mail.mailbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.CreateMailAccountCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailServerSpec;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailTestResultView;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.TestMailAccountCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.UpdateMailAccountCommand;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailHtmlSanitizerPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailQueryPort;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailTransportPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAddressPolicy;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailServerConfig;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.mail.support.audit.MailAuditOperatorResolver;
import com.codecodify.crm.core.modules.mail.support.transaction.MailWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * 个人与企业邮箱账号配置应用服务：
 * 负责邮箱账号绑定、AES-256-GCM 凭据加密保存、更新、停用删除及 SMTP/IMAP 连通性测试。
 */
@Service
@RequiredArgsConstructor
public class MailAccountApplicationService {

    private final MailAccountRepository accountRepository;
    private final MailQueryPort mailQueries;
    private final MailHtmlSanitizerPort htmlSanitizer;
    private final MailTransportPort mailTransport;
    private final MailAccountAccessHelper accessHelper;
    private final MailAuditOperatorResolver operatorResolver;
    private final MailWriteTransactions writeTransactions;
    private final Clock clock;

    /** 查询当前登录用户绑定的全部邮箱账号列表（不含任何密码信息）。 */
    @Transactional(readOnly = true)
    public List<MailAccountView> listMyAccounts() {
        long ownerUserId = accessHelper.requireCurrentUserId();
        return mailQueries.listAccountsByOwner(ownerUserId);
    }

    /** 绑定新的企业邮箱账号（保存前校验主机安全性并使用 AES-256-GCM 加密授权码）。 */
    public long createAccount(CreateMailAccountCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        long ownerUserId = accessHelper.requireCurrentUserId();
        var serverConfig = new MailServerConfig(
                command.smtpHost(),
                command.smtpPort(),
                command.smtpSsl(),
                command.imapHost(),
                command.imapPort(),
                command.imapSsl());
        accessHelper.validateServerHosts(serverConfig);

        String encryptedPassword = accessHelper.encryptPassword(command.password());
        String sanitizedSignature = sanitizeOptionalSignature(command.signatureHtml());
        MailAccount account = MailAccount.createNew(
                ownerUserId,
                command.displayName(),
                command.emailAddress(),
                serverConfig,
                command.username(),
                encryptedPassword,
                sanitizedSignature,
                command.enabled(),
                command.syncEnabled());

        try {
            return writeTransactions.required(() -> {
                if (accountRepository.findAccountByOwnerAndEmail(ownerUserId, account.emailAddress()).isPresent()) {
                    throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_DUPLICATE);
                }
                Instant now = clock.instant();
                return accountRepository.createAccount(account, operatorResolver.resolve(), now);
            });
        } catch (DuplicateKeyException ex) {
            var duplicate = new BusinessException(MailErrorCodes.MAIL_ACCOUNT_DUPLICATE);
            duplicate.initCause(ex);
            throw duplicate;
        }
    }

    /** 更新本人名下的企业邮箱配置；password 为空时保留原有加密凭据。 */
    public void updateAccount(UpdateMailAccountCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        long ownerUserId = accessHelper.requireCurrentUserId();
        var serverConfig = new MailServerConfig(
                command.smtpHost(),
                command.smtpPort(),
                command.smtpSsl(),
                command.imapHost(),
                command.imapPort(),
                command.imapSsl());
        accessHelper.validateServerHosts(serverConfig);

        String sanitizedSignature = sanitizeOptionalSignature(command.signatureHtml());
        String newEncryptedPassword = (command.password() == null || command.password().isBlank())
                ? null
                : accessHelper.encryptPassword(command.password());

        try {
            writeTransactions.required(() -> {
                MailAccount existing = accessHelper.lockOwnedAccount(command.id(), ownerUserId);
                String normalizedEmail = MailAddressPolicy.normalizeAccountEmail(command.emailAddress());
                accountRepository.findAccountByOwnerAndEmail(ownerUserId, normalizedEmail)
                        .filter(other -> other.persistedId() != existing.persistedId())
                        .ifPresent(_ -> {
                            throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_DUPLICATE);
                        });

                String passwordToUse = newEncryptedPassword != null
                        ? newEncryptedPassword
                        : existing.encryptedPassword();
                MailAccount updated = existing.updateConfig(
                        command.displayName(),
                        normalizedEmail,
                        serverConfig,
                        command.username(),
                        passwordToUse,
                        sanitizedSignature,
                        command.enabled(),
                        command.syncEnabled());
                Instant now = clock.instant();
                if (!accountRepository.updateAccount(updated, operatorResolver.resolve(), now)) {
                    throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_NOT_FOUND);
                }
            });
        } catch (DuplicateKeyException ex) {
            var duplicate = new BusinessException(MailErrorCodes.MAIL_ACCOUNT_DUPLICATE);
            duplicate.initCause(ex);
            throw duplicate;
        }
    }

    /** 逻辑删除本人绑定的邮箱账号。 */
    public void deleteAccount(long id) {
        long ownerUserId = accessHelper.requireCurrentUserId();
        writeTransactions.required(() -> {
            accessHelper.lockOwnedAccount(id, ownerUserId);
            Instant now = clock.instant();
            if (!accountRepository.logicalDeleteAccount(id, operatorResolver.resolve(), now)) {
                throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_NOT_FOUND);
            }
        });
    }

    /** 测试 SMTP 与 IMAP 服务器连通性及登录认证。 */
    public MailTestResultView testConnection(TestMailAccountCommand command) {
        if (command == null) {
            throw new InvalidParameterException("command 不能为空");
        }
        long ownerUserId = accessHelper.requireCurrentUserId();
        MailServerSpec spec = resolveTestSpec(command, ownerUserId);
        return mailTransport.testConnection(spec);
    }

    private MailServerSpec resolveTestSpec(TestMailAccountCommand command, long ownerUserId) {
        if (command.accountId() != null) {
            MailAccount existing = accessHelper.getOwnedAccount(command.accountId(), ownerUserId);
            String plainPassword = (command.password() == null || command.password().isBlank())
                    ? accessHelper.decryptPassword(existing)
                    : command.password();
            String emailAddress = isNotBlank(command.emailAddress())
                    ? MailAddressPolicy.normalizeAccountEmail(command.emailAddress())
                    : existing.emailAddress();
            String username = isNotBlank(command.username()) ? command.username().trim() : existing.username();
            var serverConfig = new MailServerConfig(
                    isNotBlank(command.smtpHost()) ? command.smtpHost() : existing.serverConfig().smtpHost(),
                    command.smtpPort() != null ? command.smtpPort() : existing.serverConfig().smtpPort(),
                    command.smtpSsl() != null ? command.smtpSsl() : existing.serverConfig().smtpSsl(),
                    isNotBlank(command.imapHost()) ? command.imapHost() : existing.serverConfig().imapHost(),
                    command.imapPort() != null ? command.imapPort() : existing.serverConfig().imapPort(),
                    command.imapSsl() != null ? command.imapSsl() : existing.serverConfig().imapSsl());
            accessHelper.validateServerHosts(serverConfig);
            return new MailServerSpec(
                    serverConfig.smtpHost(),
                    serverConfig.smtpPort(),
                    serverConfig.smtpSsl(),
                    serverConfig.imapHost(),
                    serverConfig.imapPort(),
                    serverConfig.imapSsl(),
                    emailAddress,
                    existing.displayName(),
                    username,
                    plainPassword);
        }

        if (command.smtpPort() == null || command.imapPort() == null) {
            throw new InvalidParameterException("测试连接时 smtpPort 与 imapPort 不能为空");
        }
        if (command.password() == null || command.password().isBlank()) {
            throw new InvalidParameterException("测试连接时 password 不能为空");
        }
        if (!isNotBlank(command.username()) || !isNotBlank(command.emailAddress())) {
            throw new InvalidParameterException("测试连接时邮箱地址与用户名不能为空");
        }
        var serverConfig = new MailServerConfig(
                command.smtpHost(),
                command.smtpPort(),
                command.smtpSsl() == null || command.smtpSsl(),
                command.imapHost(),
                command.imapPort(),
                command.imapSsl() == null || command.imapSsl());
        accessHelper.validateServerHosts(serverConfig);
        return new MailServerSpec(
                serverConfig.smtpHost(),
                serverConfig.smtpPort(),
                serverConfig.smtpSsl(),
                serverConfig.imapHost(),
                serverConfig.imapPort(),
                serverConfig.imapSsl(),
                MailAddressPolicy.normalizeAccountEmail(command.emailAddress()),
                command.username().trim(),
                command.username().trim(),
                command.password());
    }

    private String sanitizeOptionalSignature(String rawHtml) {
        if (rawHtml == null || rawHtml.isBlank()) {
            return null;
        }
        String sanitized = htmlSanitizer.sanitizeHtml(rawHtml);
        return (sanitized == null || sanitized.isBlank()) ? null : sanitized;
    }

    private static boolean isNotBlank(String value) {
        return value != null && !value.isBlank();
    }
}
