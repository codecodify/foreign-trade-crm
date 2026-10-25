package com.codecodify.crm.core.modules.system.support.audit;

import org.springframework.stereotype.Component;

@Component
public class DefaultAuditOperatorResolver implements AuditOperatorResolver {

    @Override
    public long resolve() {
        return 0L;
    }
}
