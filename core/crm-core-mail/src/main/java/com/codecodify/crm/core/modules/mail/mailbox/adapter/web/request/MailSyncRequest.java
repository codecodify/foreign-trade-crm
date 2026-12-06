package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request;

import com.codecodify.crm.core.modules.mail.support.web.binding.StrictMailIdDeserializer;
import jakarta.validation.constraints.NotNull;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * 手动触发单邮箱账号 IMAP 增量同步请求。
 */
public record MailSyncRequest(
        @NotNull(message = "邮箱账号 ID 不能为空")
        @JsonDeserialize(using = StrictMailIdDeserializer.class)
        Long accountId) {
}
