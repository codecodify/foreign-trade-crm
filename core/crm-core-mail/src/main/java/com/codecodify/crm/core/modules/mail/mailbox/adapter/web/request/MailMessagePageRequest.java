package com.codecodify.crm.core.modules.mail.mailbox.adapter.web.request;

import com.codecodify.crm.core.modules.mail.mailbox.application.dto.MailMessagePageQuery;
import com.codecodify.crm.core.modules.mail.support.web.binding.MailHttpIds;

/**
 * 业务邮件分页查询请求参数。
 */
public record MailMessagePageRequest(
        Integer pageNo,
        Integer pageSize,
        String accountId,
        String direction,
        String keyword) {

    public MailMessagePageQuery toQuery() {
        return new MailMessagePageQuery(
                pageNo == null ? MailMessagePageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? MailMessagePageQuery.DEFAULT_PAGE_SIZE : pageSize,
                MailHttpIds.parseOptionalPositive(accountId, "accountId"),
                direction,
                keyword);
    }
}
