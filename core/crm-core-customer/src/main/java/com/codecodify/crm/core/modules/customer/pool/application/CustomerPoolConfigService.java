package com.codecodify.crm.core.modules.customer.pool.application;

import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigUpdateCommand;
import com.codecodify.crm.core.modules.customer.pool.application.dto.PoolConfigView;
import com.codecodify.crm.core.modules.customer.pool.application.port.CustomerPoolConfigPort;
import com.codecodify.crm.core.modules.customer.pool.domain.model.CustomerPoolPolicy;
import com.codecodify.crm.core.modules.customer.pool.domain.repository.CustomerPoolConfigRepository;
import com.codecodify.crm.core.modules.customer.support.audit.CustomerAuditOperatorResolver;
import com.codecodify.crm.core.modules.customer.support.transaction.CustomerWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;

/**
 * 公海与私海额度规则配置应用服务。
 */
@Service
@RequiredArgsConstructor
public class CustomerPoolConfigService {

    private final CustomerPoolConfigRepository repository;
    private final CustomerPoolConfigPort configPort;
    private final CustomerAuditOperatorResolver operatorResolver;
    private final CustomerWriteTransactions writeTransactions;
    private final Clock clock;

    /** 查询当前公海与额度规则配置。 */
    public PoolConfigView getConfig() {
        return configPort.getConfigView();
    }

    /** 更新公海与额度规则配置。 */
    public void updateConfig(PoolConfigUpdateCommand command) {
        Objects.requireNonNull(command, "PoolConfigUpdateCommand 不能为空");
        CustomerPoolPolicy policy = new CustomerPoolPolicy(
                command.enabled(),
                command.defaultFollowExpireDays(),
                command.defaultDealExpireDays(),
                command.levelFollowDaysJson(),
                command.notifyDays(),
                command.cooldownDays(),
                command.maxOwnerCount(),
                command.dealCountInLimit(),
                command.maxLockCount(),
                command.maxClaimPerMonth());
        writeTransactions.required(() -> {
            repository.lockPolicy();
            Instant now = clock.instant();
            long operator = operatorResolver.resolve();
            repository.savePolicy(policy, operator, now);
        });
    }
}
