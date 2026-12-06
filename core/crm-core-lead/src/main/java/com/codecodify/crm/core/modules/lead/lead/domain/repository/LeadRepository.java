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

    /**
     * 重复客户合并时将被合并源客户名下的线索归并到保留主客户名下，负责人一并改为目标客户负责人。
     *
     * @return 实际更新行数
     */
    int rebindCustomerLeads(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 统计指定负责人名下处于未跟进或跟进中（status IN (0, 1)）的线索条数。 */
    long countActiveByOwner(long ownerUserId);

    /** 员工离职交接时将被交接人名下的跟进中线索批量转给接收人。 */
    int reassignActiveByOwner(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now);
}
