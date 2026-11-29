package com.codecodify.crm.core.modules.lead.lead.adapter.web.response;

import java.util.List;

/**
 * 外贸线索分页查询响应。
 */
public record LeadPageResponse(long total, List<LeadResponse> list) {

    public LeadPageResponse {
        list = List.copyOf(list);
    }
}
