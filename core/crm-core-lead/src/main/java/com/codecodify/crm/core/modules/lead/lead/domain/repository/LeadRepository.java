package com.codecodify.crm.core.modules.lead.lead.domain.repository;

import com.codecodify.crm.core.modules.lead.lead.domain.model.Lead;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸线索（{@link Lead}）领域仓储接口。
 */
public interface LeadRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的线索聚合。 */
    Optional<Lead> lockById(long id);

    /** 插入新线索并返回生成的雪花主键 ID。 */
    long create(Lead lead, long operator, Instant now);

    /** 按线索聚合登记的变更集更新持久化行。 */
    boolean update(Lead lead, long operator, Instant now);

    /** 逻辑删除指定线索并写入审计字段。 */
    boolean delete(long id, long operator, Instant now);
}
