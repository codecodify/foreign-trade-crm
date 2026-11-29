package com.codecodify.crm.core.modules.inquiry.inbox.application;

import com.codecodify.crm.core.modules.inquiry.inbox.application.port.InquiryQueryPort;
import com.codecodify.crm.core.modules.lead.api.LeadReferenceDeleteGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 询盘对线索删除的保护（包内可见）：仍有未删除的询盘关联该线索（{@code lead_id}）时阻止删除线索。
 */
@Component
@RequiredArgsConstructor
class InquiryLeadReferenceDeleteGuard implements LeadReferenceDeleteGuard {

    private final InquiryQueryPort inquiryQueries;

    @Override
    public boolean hasActiveReferenceForUpdate(long leadId) {
        return inquiryQueries.existsActiveByLeadIdForUpdate(leadId);
    }
}
