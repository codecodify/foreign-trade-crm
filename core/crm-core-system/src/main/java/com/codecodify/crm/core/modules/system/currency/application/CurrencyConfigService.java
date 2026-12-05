package com.codecodify.crm.core.modules.system.currency.application;

import com.codecodify.crm.core.common.error.InvalidParameterException;
import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigUpdateCommand;
import com.codecodify.crm.core.modules.system.currency.application.dto.CurrencyConfigView;
import com.codecodify.crm.core.modules.system.currency.application.dto.ExchangeRateView;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyCode;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyConfig;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRate;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRates;
import com.codecodify.crm.core.modules.system.currency.domain.repository.CurrencyConfigRepository;
import com.codecodify.crm.core.modules.system.support.audit.AuditOperatorResolver;
import com.codecodify.crm.core.modules.system.support.transaction.SystemWriteTransactions;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

/**
 * 企业币种设置应用服务：读取、首次设置主币种与整体替换固定汇率。
 * “主币种只能设置一次”“汇率不能包含主币种”等规则由 {@link CurrencyConfig} 领域对象维护。
 */
@Service
@RequiredArgsConstructor
public class CurrencyConfigService {

    private final CurrencyConfigRepository repository;
    /** 统一审计时刻。 */
    private final Clock clock;
    /** 审计操作人解析器。 */
    private final AuditOperatorResolver operatorResolver;
    private final SystemWriteTransactions writeTransactions;

    /** 读取企业币种设置；数据行缺失时按尚未设置主币种的初始状态返回。 */
    @Transactional(readOnly = true)
    public CurrencyConfigView getConfig() {
        return toView(repository.findConfig().orElseGet(CurrencyConfig::initial));
    }

    /**
     * 更新企业币种设置：先锁住配置行再校验与写入，两个人同时首次设置主币种时不会互相覆盖。
     * 未传的字段保持不变；传了固定汇率则整体替换；提交内容与现状相同时不产生写入。
     */
    public CurrencyConfigView updateConfig(CurrencyConfigUpdateCommand command) {
        Objects.requireNonNull(command, "CurrencyConfigUpdateCommand 不能为空");
        return writeTransactions.required(() -> updateInTransaction(command));
    }

    private CurrencyConfigView updateInTransaction(CurrencyConfigUpdateCommand command) {
        CurrencyConfig current = repository.lockConfig().orElseGet(CurrencyConfig::initial);
        CurrencyConfig updated = current;
        if (command.mainCurrency() != null) {
            updated = updated.withMainCurrency(CurrencyCode.parse(command.mainCurrency()));
        }
        boolean replaceRates = command.fixedRates() != null;
        if (replaceRates) {
            updated = updated.withFixedRates(toRates(command.fixedRates()));
        }
        if (updated.equals(current)) {
            return toView(updated);
        }

        long operator = operatorResolver.resolve();
        Instant now = clock.instant();
        if (current.mainCurrency() == null && updated.mainCurrency() != null) {
            repository.updateMainCurrency(updated.mainCurrency(), operator, now);
        }
        if (replaceRates) {
            repository.replaceFixedRates(updated.fixedRates(), operator, now);
        }
        return toView(updated);
    }

    /** 请求中的汇率转为领域集合并按币种排序，保证每次返回的顺序稳定。 */
    private static ExchangeRates toRates(List<ExchangeRateView> items) {
        return new ExchangeRates(items.stream()
                .map(item -> {
                    if (item == null) {
                        throw new InvalidParameterException("fixedRates 不能包含空元素");
                    }
                    return ExchangeRate.of(item.currency(), item.rate());
                })
                .sorted(Comparator.comparing(rate -> rate.currency().value()))
                .toList());
    }

    private static CurrencyConfigView toView(CurrencyConfig config) {
        return new CurrencyConfigView(
                config.mainCurrency() == null ? null : config.mainCurrency().value(),
                config.fixedRates().items().stream()
                        .map(item -> new ExchangeRateView(item.currency().value(), item.rate()))
                        .toList());
    }
}
