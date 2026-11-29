package com.codecodify.crm.core.modules.opportunity.support.audit;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 默认的 Opportunity 审计操作人解析器：通过 {@link CurrentUserAccessor} 获取当前登录用户 ID。
 */
@Component
@RequiredArgsConstructor
public class DefaultOpportunityAuditOperatorResolver implements OpportunityAuditOperatorResolver {

    private final CurrentUserAccessor currentUserAccessor;

    @Override
    public long resolve() {
        return currentUserAccessor.getCurrentUser()
                .map(LoginUser::id)
                .orElse(0L);
    }
}
