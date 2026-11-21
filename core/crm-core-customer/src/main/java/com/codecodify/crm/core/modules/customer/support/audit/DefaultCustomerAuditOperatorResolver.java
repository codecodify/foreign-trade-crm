package com.codecodify.crm.core.modules.customer.support.audit;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 默认的审计操作人解析器：通过 {@link CurrentUserAccessor} 获取当前登录用户 ID；
 * 无登录上下文时返回 0。
 */
@Component
@RequiredArgsConstructor
public class DefaultCustomerAuditOperatorResolver implements CustomerAuditOperatorResolver {

    private final CurrentUserAccessor currentUserAccessor;

    @Override
    public long resolve() {
        return currentUserAccessor.getCurrentUser()
                .map(LoginUser::id)
                .orElse(0L);
    }
}
