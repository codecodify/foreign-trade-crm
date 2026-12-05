package com.codecodify.crm.core.modules.system.currency.infrastructure.persistence;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyCode;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyConfig;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRate;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRates;
import com.codecodify.crm.core.modules.system.currency.domain.repository.CurrencyConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** 企业币种设置仓储的 MyBatis 实现：单行配置表加固定的子表。 */
@Repository
@RequiredArgsConstructor
public class CurrencyPersistenceAdapter implements CurrencyConfigRepository {

    /** 单行配置的固定主键。 */
    private static final long CONFIG_ID = 1L;

    private final CurrencyConfigMapper configMapper;
    private final CurrencyRateMapper rateMapper;

    /** 加行锁读取币种设置及其全部有效固定汇率。 */
    @Override
    public Optional<CurrencyConfig> lockConfig() {
        return Optional.ofNullable(configMapper.selectByIdForUpdate(CONFIG_ID)).map(this::toDomain);
    }

    /** 读取币种设置及其全部有效固定汇率。 */
    @Override
    public Optional<CurrencyConfig> findConfig() {
        return Optional.ofNullable(configMapper.selectById(CONFIG_ID)).map(this::toDomain);
    }

    /** 把主币种写入单行配置；配置行不存在或已删除时写入失败。 */
    @Override
    public void updateMainCurrency(CurrencyCode mainCurrency, long operator, Instant now) {
        var update = Wrappers.<CurrencyConfigPO>lambdaUpdate()
                .eq(CurrencyConfigPO::getId, CONFIG_ID)
                .set(CurrencyConfigPO::getMainCurrency, mainCurrency.value())
                .set(CurrencyConfigPO::getUpdater, operator)
                .set(CurrencyConfigPO::getUpdateTime, now);
        if (configMapper.update(null, update) != 1) {
            throw new IllegalStateException("币种设置行不存在或已删除，无法写入主币种");
        }
    }

    /**
     * 用给定汇率整体替换固定汇率：已存在的币种原地改汇率，新币种插入，本次未提交的币种逻辑删除。
     * 调用前已持有配置行锁，读取、比对与写入不会被其他修改插队。
     */
    @Override
    public void replaceFixedRates(ExchangeRates rates, long operator, Instant now) {
        Map<String, CurrencyRatePO> active = new TreeMap<>();
        for (CurrencyRatePO row : rateMapper.selectActiveRates()) {
            active.put(row.getCurrency(), row);
        }
        for (ExchangeRate rate : rates.items()) {
            CurrencyRatePO existing = active.remove(rate.currency().value());
            if (existing == null) {
                if (rateMapper.insert(CurrencyRatePO.fromNew(rate, operator, now)) != 1) {
                    throw new IllegalStateException("固定汇率写入失败：" + rate.currency().value());
                }
            } else if (existing.getRate().compareTo(rate.rate()) != 0) {
                var update = Wrappers.<CurrencyRatePO>lambdaUpdate()
                        .eq(CurrencyRatePO::getId, existing.getId())
                        .set(CurrencyRatePO::getRate, rate.rate())
                        .set(CurrencyRatePO::getUpdater, operator)
                        .set(CurrencyRatePO::getUpdateTime, now);
                if (rateMapper.update(null, update) != 1) {
                    throw new IllegalStateException("固定汇率更新失败：" + rate.currency().value());
                }
            }
        }
        // 留在 active 里的是本次没有再提交的币种
        for (CurrencyRatePO removed : active.values()) {
            if (rateMapper.logicalDeleteWithAudit(removed.getId(), operator, now, now.toEpochMilli()) != 1) {
                throw new IllegalStateException("固定汇率删除失败：" + removed.getCurrency());
            }
        }
    }

    private CurrencyConfig toDomain(CurrencyConfigPO row) {
        return row.toDomain(rateMapper.selectActiveRates());
    }
}
