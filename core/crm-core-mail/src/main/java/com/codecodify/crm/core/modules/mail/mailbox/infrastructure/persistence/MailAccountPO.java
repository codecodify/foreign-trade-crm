package com.codecodify.crm.core.modules.mail.mailbox.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailAccountView;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailAccount;
import com.codecodify.crm.core.modules.mail.mailbox.domain.model.MailServerConfig;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * 企业邮箱账号配置持久化对象，对应表 {@code crm_mail_account}。
 */
@Getter
@Setter
@NoArgsConstructor
@TableName("crm_mail_account")
public class MailAccountPO {

    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    private Long ownerUserId;
    private String displayName;
    private String emailAddress;
    private String smtpHost;
    private Integer smtpPort;
    private Boolean smtpSsl;
    private String imapHost;
    private Integer imapPort;
    private Boolean imapSsl;
    private String username;
    private String encryptedPassword;
    private String signatureHtml;
    private Boolean enabled;
    private Boolean syncEnabled;
    private Long lastSyncUid;
    private Instant lastSyncTime;
    private String lastSyncError;

    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;

    @TableField("deleted_millis")
    @TableLogic(value = "0", delval = "ROUND(UNIX_TIMESTAMP(UTC_TIMESTAMP(3)) * 1000)")
    private Long deletedMillis;

    static MailAccountPO fromNew(MailAccount account, long operator, Instant now) {
        var po = new MailAccountPO();
        po.setOwnerUserId(account.ownerUserId());
        po.setDisplayName(account.displayName());
        po.setEmailAddress(account.emailAddress());
        po.setSmtpHost(account.serverConfig().smtpHost());
        po.setSmtpPort(account.serverConfig().smtpPort());
        po.setSmtpSsl(account.serverConfig().smtpSsl());
        po.setImapHost(account.serverConfig().imapHost());
        po.setImapPort(account.serverConfig().imapPort());
        po.setImapSsl(account.serverConfig().imapSsl());
        po.setUsername(account.username());
        po.setEncryptedPassword(account.encryptedPassword());
        po.setSignatureHtml(account.signatureHtml());
        po.setEnabled(account.enabled());
        po.setSyncEnabled(account.syncEnabled());
        po.setLastSyncUid(account.lastSyncUid());
        po.setLastSyncTime(account.lastSyncTime());
        po.setLastSyncError(account.lastSyncError());
        po.setCreator(operator);
        po.setCreateTime(now);
        po.setUpdater(operator);
        po.setUpdateTime(now);
        po.setDeletedMillis(0L);
        return po;
    }

    MailAccount toDomain() {
        return new MailAccount(
                id,
                ownerUserId == null ? 0L : ownerUserId,
                displayName,
                emailAddress,
                new MailServerConfig(
                        smtpHost,
                        smtpPort == null ? 465 : smtpPort,
                        Boolean.TRUE.equals(smtpSsl),
                        imapHost,
                        imapPort == null ? 993 : imapPort,
                        Boolean.TRUE.equals(imapSsl)),
                username,
                encryptedPassword,
                signatureHtml,
                Boolean.TRUE.equals(enabled),
                Boolean.TRUE.equals(syncEnabled),
                lastSyncUid,
                lastSyncTime,
                lastSyncError,
                createTime);
    }

    MailAccountView toView() {
        return new MailAccountView(
                id,
                ownerUserId == null ? 0L : ownerUserId,
                displayName,
                emailAddress,
                smtpHost,
                smtpPort == null ? 465 : smtpPort,
                Boolean.TRUE.equals(smtpSsl),
                imapHost,
                imapPort == null ? 993 : imapPort,
                Boolean.TRUE.equals(imapSsl),
                username,
                signatureHtml,
                Boolean.TRUE.equals(enabled),
                Boolean.TRUE.equals(syncEnabled),
                lastSyncUid,
                lastSyncTime,
                lastSyncError,
                createTime);
    }
}
