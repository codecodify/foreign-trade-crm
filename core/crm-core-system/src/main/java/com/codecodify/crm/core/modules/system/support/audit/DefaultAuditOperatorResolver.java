package com.codecodify.crm.core.modules.system.support.audit;

import com.codecodify.crm.core.modules.system.api.auth.CurrentUserAccessor;
import org.springframework.stereotype.Component;

/**
 * 写操作的审计操作者来源：有真实登录身份时取其用户 ID，无登录（种子、系统任务、
 * 后台清理）时返回 0（系统），不伪造管理员身份。01 认证登录落地后由本实现接通
 * {@link CurrentUserAccessor}，使部门/用户 HTTP 写操作记录真实操作者。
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
