package com.codecodify.crm.core.modules.system.currency.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.system.currency.domain.model.ExchangeRate;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * 对应数据库表 {@code sys_currency_rate}（固定汇率：1 单位某币种可兑换的主币种金额）。
 */
@Getter
@Setter
@TableName("sys_currency_rate")
public class CurrencyRatePO {

    /** 主键，雪花 ID。 */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 币种（ISO 4217 代码）。 */
    private String currency;

    /** 1 单位该币种可兑换的主币种金额，保留 6 位小数。 */
    private BigDecimal rate;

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

    /** 构造待插入的固定汇率行。 */
    static CurrencyRatePO fromNew(ExchangeRate rate, long operator, Instant now) {
        var row = new CurrencyRatePO();
        row.currency = rate.currency().value();
        row.rate = rate.rate();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }

    /** 恢复为领域对象。 */
    ExchangeRate toDomain() {
        return ExchangeRate.of(currency, rate);
    }
}
