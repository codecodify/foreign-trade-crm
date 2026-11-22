package com.codecodify.crm.core.modules.activity.support.audit;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import com.codecodify.crm.core.modules.system.api.auth.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 默认的 Activity 审计操作人解析器：通过 {@link CurrentUserAccessor} 获取当前登录用户 ID。
 */
@Component
@RequiredArgsConstructor
public class DefaultActivityAuditOperatorResolver implements ActivityAuditOperatorResolver {

    private final CurrentUserAccessor currentUserAccessor;

    @Override
    public long resolve() {
        return currentUserAccessor.getCurrentUser()
                .map(LoginUser::id)
                .orElse(0L);
    }
}
