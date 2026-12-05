package com.codecodify.crm.core.modules.system.currency.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyCode;
import com.codecodify.crm.core.modules.system.currency.domain.model.CurrencyConfig;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRates;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;
import java.util.List;

/**
 * 对应数据库表 {@code sys_currency_config}（企业币种设置单行配置，主键固定为 1）。
 */
@Getter
@Setter
@TableName("sys_currency_config")
public class CurrencyConfigPO {

    /** 固定主键 1。 */
    @TableId(value = "id", type = IdType.INPUT)
    private Long id;

    /** 主币种（ISO 4217 代码）；尚未设置时为 null。 */
    private String mainCurrency;

    /** 创建人用户 ID。 */
    private Long creator;

    /** 创建时间（UTC）。 */
    private Instant createTime;

    /** 最后更新人用户 ID。 */
    private Long updater;

    /** 最后更新时间（UTC）。 */
    private Instant updateTime;

    /** 逻辑删除时间戳（UTC 毫秒），0 表示未删除。 */
    @TableLogic
    private Long deletedMillis = 0L;

    /** 连同全部有效固定汇率恢复为领域对象。 */
    CurrencyConfig toDomain(List<CurrencyRatePO> rates) {
        return new CurrencyConfig(
                mainCurrency == null ? null : new CurrencyCode(mainCurrency),
                new ExchangeRates(rates.stream().map(CurrencyRatePO::toDomain).toList()));
    }
}
