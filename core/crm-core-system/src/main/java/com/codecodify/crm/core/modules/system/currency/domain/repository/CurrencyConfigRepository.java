package com.codecodify.crm.core.modules.system.currency.domain.repository;

import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyConfig;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyCode;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRates;

import java.time.Instant;
import java.util.Optional;

/**
 * 企业币种设置仓储（全局只有一份）。
 * 写方法必须在写事务内、且已通过 {@link #lockConfig()} 取得配置行锁之后调用。
 */
public interface CurrencyConfigRepository {

    /** 加行锁读取币种设置（含全部有效固定汇率）；调用方必须在写事务内调用。 */
    Optional<CurrencyConfig> lockConfig();

    /** 读取币种设置（含全部有效固定汇率）；数据行缺失时返回空。 */
    Optional<CurrencyConfig> findConfig();

    /** 写入主币种（仅首次设置时调用）。 */
    void updateMainCurrency(CurrencyCode mainCurrency, long operator, Instant now);

    /** 用给定汇率整体替换现有固定汇率。 */
    void replaceFixedRates(ExchangeRates rates, long operator, Instant now);
}
