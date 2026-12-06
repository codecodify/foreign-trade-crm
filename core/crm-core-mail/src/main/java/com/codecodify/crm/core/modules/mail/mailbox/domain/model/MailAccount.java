package com.codecodify.crm.core.modules.mail.mailbox.domain.model;

import com.codecodify.crm.core.common.error.BusinessException;
import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.mail.MailErrorCodes;

import java.time.Instant;

/**
 * 业务员企业邮箱绑定账号领域模型（不对外暴露密码明文）。
 */
public record MailAccount(
        Long id,
        long ownerUserId,
        String displayName,
        String emailAddress,
        MailServerConfig serverConfig,
        String username,
        String encryptedPassword,
        String signatureHtml,
        boolean enabled,
        boolean syncEnabled,
        Long lastSyncUid,
        Instant lastSyncTime,
        String lastSyncError,
        Instant createTime) {

    public static MailAccount createNew(
            long ownerUserId,
            String displayName,
            String emailAddress,
            MailServerConfig serverConfig,
            String username,
            String encryptedPassword,
            String signatureHtml,
            boolean enabled,
            boolean syncEnabled) {
        if (ownerUserId <= 0L) {
            throw new InvalidParameterException("ownerUserId 必须大于 0");
        }
        String normalizedName = normalizeDisplayName(displayName);
        String normalizedEmail = MailAddressPolicy.normalizeAccountEmail(emailAddress);
        String normalizedUser = normalizeUsername(username);
        if (encryptedPassword == null || encryptedPassword.isBlank()) {
            throw new InvalidParameterException("邮箱密码或授权码不能为空");
        }
        if (serverConfig == null) {
            throw new InvalidParameterException("邮箱服务器配置不能为空");
        }
        return new MailAccount(
                null,
                ownerUserId,
                normalizedName,
                normalizedEmail,
                serverConfig,
                normalizedUser,
                encryptedPassword,
                signatureHtml,
                enabled,
                syncEnabled,
                null,
                null,
                null,
                null);
    }

    public MailAccount updateConfig(
            String displayName,
            String emailAddress,
            MailServerConfig serverConfig,
            String username,
            String encryptedPasswordToUse,
            String signatureHtml,
            boolean enabled,
            boolean syncEnabled) {
        String normalizedName = normalizeDisplayName(displayName);
        String normalizedEmail = MailAddressPolicy.normalizeAccountEmail(emailAddress);
        String normalizedUser = normalizeUsername(username);
        if (encryptedPasswordToUse == null || encryptedPasswordToUse.isBlank()) {
            throw new InvalidParameterException("邮箱密码或授权码不能为空");
        }
        if (serverConfig == null) {
            throw new InvalidParameterException("邮箱服务器配置不能为空");
        }
        return new MailAccount(
                id,
                ownerUserId,
                normalizedName,
                normalizedEmail,
                serverConfig,
                normalizedUser,
                encryptedPasswordToUse,
                signatureHtml,
                enabled,
                syncEnabled,
                lastSyncUid,
                lastSyncTime,
                lastSyncError,
                createTime);
    }

    public MailAccount recordSyncSuccess(Long latestUid, Instant syncTime) {
        Long effectiveUid = (latestUid != null && (lastSyncUid == null || latestUid > lastSyncUid))
                ? latestUid
                : lastSyncUid;
        return new MailAccount(
                id,
                ownerUserId,
                displayName,
                emailAddress,
                serverConfig,
                username,
                encryptedPassword,
                signatureHtml,
                enabled,
                syncEnabled,
                effectiveUid,
                syncTime,
                null,
                createTime);
    }

    public MailAccount recordSyncFailure(String errorSummary, Instant syncTime) {
        String truncated = errorSummary == null ? "同步失败" : errorSummary.trim();
        if (truncated.length() > 480) {
            truncated = truncated.substring(0, 480);
        }
        return new MailAccount(
                id,
                ownerUserId,
                displayName,
                emailAddress,
                serverConfig,
                username,
                encryptedPassword,
                signatureHtml,
                enabled,
                syncEnabled,
                lastSyncUid,
                syncTime,
                truncated,
                createTime);
    }

    public void ensureOwnedBy(long userId) {
        if (this.ownerUserId != userId) {
            throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_ACCESS_DENIED);
        }
    }

    public void ensureEnabled() {
        if (!this.enabled) {
            throw new BusinessException(MailErrorCodes.MAIL_ACCOUNT_DISABLED);
        }
    }

    public long persistedId() {
        if (id == null || id <= 0L) {
            throw new IllegalStateException("邮箱账号尚未持久化");
        }
        return id;
    }

    private static String normalizeDisplayName(String raw) {
        String text = MailAddressPolicy.normalizeOptionalHeaderText(raw, "displayName", 100);
        if (text == null) {
            throw new InvalidParameterException("发件显示名称不能为空");
        }
        return text;
    }

    private static String normalizeUsername(String raw) {
        String text = MailAddressPolicy.normalizeOptionalHeaderText(raw, "username", 255);
        if (text == null) {
            throw new InvalidParameterException("邮箱登录用户名不能为空");
        }
        return text;
    }
}
