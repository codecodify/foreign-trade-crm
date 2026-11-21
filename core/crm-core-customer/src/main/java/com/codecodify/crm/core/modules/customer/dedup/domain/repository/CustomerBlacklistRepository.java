package com.codecodify.crm.core.modules.customer.dedup.domain.repository;

import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistEntry;
import com.codecodify.crm.core.modules.customer.dedup.domain.model.BlacklistMatchType;

import java.time.Instant;
import java.util.Optional;

/**
 * 客户建档黑名单写仓储接口，仅面向领域模型与基础类型。
 */
public interface CustomerBlacklistRepository {

    /** 按主键加行锁读取未删除黑名单条目。 */
    Optional<BlacklistEntry> lockById(long id);

    /** 插入新建黑名单条目并返回雪花 ID。 */
    long create(BlacklistEntry entry, long operator, Instant now);

    /** 按变更字段集更新黑名单条目。 */
    boolean update(BlacklistEntry entry, long operator, Instant now);

    /** 逻辑删除黑名单条目并写入删除审计。 */
    boolean delete(long id, long operator, Instant now);

    /** 检查是否已存在相同匹配类型与规范化值的未删除黑名单条目。 */
    boolean existsActiveByTypeAndValue(BlacklistMatchType matchType, String normalizedValue);
}
