package com.codecodify.crm.core.composition.support.scheduling;

import com.codecodify.crm.core.modules.mail.mailbox.application.MailMessageApplicationService;
import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailSyncResultView;
import com.codecodify.crm.core.modules.system.api.datapermission.DataPermissionApi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;

import java.util.List;
import java.util.Set;

/**
 * 企业邮箱定时收件同步任务：按配置间隔拉取已启用自动同步的邮箱新邮件并自动匹配客户档案。
 */
public class MailSyncScheduler {

    private static final Logger log = LoggerFactory.getLogger(MailSyncScheduler.class);

    private final MailMessageApplicationService mailMessageService;
    private final DataPermissionApi dataPermissionApi;
    private final boolean syncEnabled;

    public MailSyncScheduler(
            MailMessageApplicationService mailMessageService,
            DataPermissionApi dataPermissionApi,
            @Value("${crm.mail.sync.enabled:true}") boolean syncEnabled) {
        this.mailMessageService = mailMessageService;
        this.dataPermissionApi = dataPermissionApi;
        this.syncEnabled = syncEnabled;
    }

    @Scheduled(fixedDelayString = "${crm.mail.sync.interval-ms:600000}",
            initialDelayString = "${crm.mail.sync.initial-delay-ms:120000}")
    public void runScheduledSync() {
        if (!syncEnabled) {
            return;
        }
        try {
            List<MailSyncResultView> results = dataPermissionApi.callWithSystemBypass(
                    Set.of("customer", "inquiry"),
                    mailMessageService::syncAllEnabledAccounts);
            int totalFetched = results.stream().mapToInt(MailSyncResultView::fetchedCount).sum();
            if (totalFetched > 0) {
                log.info("企业邮箱定时收件同步完成：检查 {} 个账号，新入库 {} 封邮件", results.size(), totalFetched);
            }
        } catch (RuntimeException ex) {
            log.warn("企业邮箱定时收件同步异常，将在下个周期重试：{}", ex.getMessage());
        }
    }
}
