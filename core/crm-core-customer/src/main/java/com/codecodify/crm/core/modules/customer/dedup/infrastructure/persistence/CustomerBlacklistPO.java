package com.codecodify.crm.core.modules.customer.dedup.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.codecodify.crm.core.modules.customer.dedup.application.dto.BlacklistView;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistEntry;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistStatus;
import lombok.Getter;
import lombok.Setter;

import java.time.Instant;

/**
 * 客户建档黑名单表持久化对象，对应 crm_customer_blacklist 表。
 * 内聚承担与领域聚合 {@link BlacklistEntry} 及只读视图 {@link BlacklistView} 的双向映射职责。
 */
@Getter
@Setter
@TableName("crm_customer_blacklist")
public class CustomerBlacklistPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;
    private Integer matchType;
    private String matchValue;
    private String normalizedValue;
    private String reason;
    private Integer status;
    private Long creator;
    private Instant createTime;
    private Long updater;
    private Instant updateTime;
    @TableLogic
    private Long deletedMillis = 0L;

    static CustomerBlacklistPO fromNew(BlacklistEntry entry, long operator, Instant now) {
        var row = new CustomerBlacklistPO();
        row.matchType = entry.matchType().code();
        row.matchValue = entry.matchValue();
        row.normalizedValue = entry.normalizedValue();
        row.reason = entry.reason();
        row.status = entry.status().code();
        row.creator = operator;
        row.createTime = now;
        row.updater = operator;
        row.updateTime = now;
        return row;
    }

    BlacklistEntry toDomain() {
        return BlacklistEntry.restore(
                id,
                BlacklistMatchType.fromCode(matchType),
                matchValue,
                normalizedValue,
                reason,
                BlacklistStatus.fromCodeOrDefault(status));
    }

    BlacklistView toView() {
        return new BlacklistView(
                id,
                matchType,
                matchValue,
                normalizedValue,
                reason,
                status == null ? 0 : status,
                createTime);
    }
}
