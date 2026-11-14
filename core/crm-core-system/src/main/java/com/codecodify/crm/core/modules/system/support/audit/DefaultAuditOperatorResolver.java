package com.codecodify.crm.core.modules.system.support.audit;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import org.springframework.stereotype.Component;

/**
 * 默认的审计操作人解析器：通过 {@link CurrentUserAccessor} 获取当前登录用户 ID；
 * 无登录上下文（数据初始化、后台任务等）时返回 0（系统）。
 */
@Component
public class DefaultAuditOperatorResolver implements AuditOperatorResolver {

    private final CurrentUserAccessor currentUserAccessor;

    public DefaultAuditOperatorResolver(CurrentUserAccessor currentUserAccessor) {
        this.currentUserAccessor = currentUserAccessor;
    }

    @Override
    public long resolve() {
        return currentUserAccessor.getCurrentUser()
                .map(com.codecodify.crm.core.modules.system.api.auth.LoginUser::id)
                .orElse(0L);
    }
}
