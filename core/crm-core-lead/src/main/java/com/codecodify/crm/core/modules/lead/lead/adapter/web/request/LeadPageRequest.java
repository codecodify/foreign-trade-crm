package com.codecodify.crm.core.modules.lead.lead.adapter.web.request;

import com.codecodify.crm.core.modules.lead.lead.application.dto.LeadPageQuery;
import com.codecodify.crm.core.modules.lead.support.web.binding.LeadHttpIds;

/**
 * 线索分页查询 HTTP 请求参数。
 */
public record LeadPageRequest(
        Integer pageNo,
        Integer pageSize,
        Integer status,
        String source,
        String ownerUserId,
        String keyword) {

    public LeadPageQuery toQuery() {
        return new LeadPageQuery(
                pageNo == null ? LeadPageQuery.DEFAULT_PAGE_NO : pageNo,
                pageSize == null ? LeadPageQuery.DEFAULT_PAGE_SIZE : pageSize,
                status,
                source,
                LeadHttpIds.parseOptionalPositive(ownerUserId, "ownerUserId"),
                keyword);
    }
}
