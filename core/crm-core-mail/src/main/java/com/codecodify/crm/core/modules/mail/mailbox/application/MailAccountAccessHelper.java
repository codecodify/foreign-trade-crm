package com.codecodify.crm.core.modules.mail.mailbox.application;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailServerSpec;
import com.codecodify.crm.core.modules.mail.mailbox.application.port.MailSecretCipherPort;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailServerConfig;
import com.codecodify.crm.core.modules.mail.mailbox.domain.repository.MailAccountRepository;
import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/**
 * 邮箱账号归属校验、主机安全检查与凭据加解密协作组件（包内可见）。
 */
@Component
class MailAccountAccessHelper {

    private final MailAccountRepository accountRepository;
    private final MailSecretCipherPort secretCipher;
    private final CurrentUserAccessor currentUserAccessor;
    private final boolean allowLoopbackHosts;

    MailAccountAccessHelper(
            MailAccountRepository accountRepository,
            MailSecretCipherPort secretCipher,
            CurrentUserAccessor currentUserAccessor,
            @Value("${crm.mail.allow-loopback-hosts:false}") boolean allowLoopbackHosts) {
        this.accountRepository = accountRepository;
        this.secretCipher = secretCipher;
        this.currentUserAccessor = currentUserAccessor;
        this.allowLoopbackHosts = allowLoopbackHosts;
    }

    long requireCurrentUserId() {
        return currentUserAccessor.getCurrentUser()
                .filter(user -> !user.passwordChangeRequired())
                .map(LoginUser::id)
                .orElseThrow(() -> new AccessDeniedException("未获取到有效登录身份"));
    }

    MailAccount getOwnedAccount(long accountId, long ownerUserId) {
        if (accountId <= 0L) {
            throw new InvalidParameterException("accountId 必须大于 0");
        }
        MailAccount account = accountRepository.findAccountById(accountId)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_ACCOUNT_NOT_FOUND));
        account.ensureOwnedBy(ownerUserId);
        return account;
    }

    MailAccount lockOwnedAccount(long accountId, long ownerUserId) {
        if (accountId <= 0L) {
            throw new InvalidParameterException("accountId 必须大于 0");
        }
        MailAccount account = accountRepository.lockAccountById(accountId)
                .orElseThrow(() -> new BusinessException(MailErrorCodes.MAIL_ACCOUNT_NOT_FOUND));
        account.ensureOwnedBy(ownerUserId);
        return account;
    }

    void validateServerHosts(MailServerConfig serverConfig) {
        serverConfig.validateHosts(allowLoopbackHosts);
    }

    String encryptPassword(String plainPassword) {
        if (plainPassword == null || plainPassword.isBlank()) {
            throw new InvalidParameterException("邮箱密码或授权码不能为空");
        }
        return secretCipher.encrypt(plainPassword);
    }

    String decryptPassword(MailAccount account) {
        return secretCipher.decrypt(account.encryptedPassword());
    }

    MailServerSpec buildServerSpec(MailAccount account, String plainPassword) {
        validateServerHosts(account.serverConfig());
        return new MailServerSpec(
                account.serverConfig().smtpHost(),
                account.serverConfig().smtpPort(),
                account.serverConfig().smtpSsl(),
                account.serverConfig().imapHost(),
                account.serverConfig().imapPort(),
                account.serverConfig().imapSsl(),
                account.emailAddress(),
                account.displayName(),
                account.username(),
                plainPassword);
    }
}
