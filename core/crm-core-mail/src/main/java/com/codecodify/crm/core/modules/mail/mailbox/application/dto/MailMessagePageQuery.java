package com.codecodify.crm.core.modules.mail.mailbox.application.dto;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.common.pagination.PageSize;

import java.util.Locale;

/**
 * 业务邮件列表分页查询条件。
 */
public record MailMessagePageQuery(
        int pageNo,
        int pageSize,
        Long accountId,
        String direction,
        String keyword) {

    public static final int DEFAULT_PAGE_NO = 1;
    public static final int DEFAULT_PAGE_SIZE = 20;

    public MailMessagePageQuery {
        if (pageNo < 1) {
            throw new InvalidParameterException("pageNo 必须大于等于 1");
        }
        pageSize = PageSize.normalize(pageSize);
        if (accountId != null && accountId <= 0L) {
            throw new InvalidParameterException("accountId 必须大于 0");
        }
        if (direction == null || direction.isBlank()) {
            direction = null;
        } else {
            String normalized = direction.trim().toUpperCase(Locale.ROOT);
            if (!"INBOUND".equals(normalized) && !"OUTBOUND".equals(normalized)) {
                throw new InvalidParameterException("direction 仅支持 INBOUND 或 OUTBOUND");
            }
            direction = normalized;
        }
        keyword = (keyword == null || keyword.isBlank()) ? null : keyword.trim();
    }

    public static MailMessagePageQuery defaultQuery() {
        return new MailMessagePageQuery(DEFAULT_PAGE_NO, DEFAULT_PAGE_SIZE, null, null, null);
    }
}
