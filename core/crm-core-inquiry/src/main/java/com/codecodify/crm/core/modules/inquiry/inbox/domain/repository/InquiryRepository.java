package com.codecodify.crm.core.modules.inquiry.inbox.domain.repository;

import com.codecodify.crm.core.modules.inquiry.inbox.domain.model.Inquiry;

import java.time.Instant;
import java.util.Optional;

/**
 * 外贸询盘（{@link Inquiry}）领域仓储接口。
 */
public interface InquiryRepository {

    /** 按主键加行锁（{@code SELECT ... FOR UPDATE}）加载未删除的询盘聚合。 */
    Optional<Inquiry> lockById(long id);

    /** 插入新询盘并返回生成的雪花主键 ID。 */
    long create(Inquiry inquiry, long operator, Instant now);

    /** 按询盘聚合登记的变更集更新持久化行。 */
    boolean update(Inquiry inquiry, long operator, Instant now);

    /**
     * 原子条件更新抢单（{@code WHERE id = #{id} AND status = 2 AND owner_user_id IS NULL}），
     * 确保并发抢单时仅一人成功。
     */
    boolean claimPendingInquiryConditionally(
            long id,
            long ownerUserId,
            Long deptId,
            Instant assignTime,
            Instant slaDeadlineTime,
            long operator,
            Instant updateTime);

    /** 统计指定业务员名下尚未首次回复的待处理已分配询盘条数（用于抢单上限校验）。 */
    long countPendingReplyByOwner(long ownerUserId);

    /** 逻辑删除指定询盘并写入审计字段。 */
    boolean delete(long id, long operator, Instant now);

    /**
     * 重复客户合并时将被合并源客户名下的询盘归并到保留主客户名下，负责人一并改为目标客户负责人。
     *
     * @return 实际更新行数
     */
    int rebindCustomerInquiries(
            long sourceCustomerId,
            long targetCustomerId,
            Long targetOwnerUserId,
            Long targetDeptId,
            long operator,
            Instant now);

    /** 统计指定负责人名下处于已分配或已回复（status IN (3, 4)）的进行中询盘条数。 */
    long countActiveByOwner(long ownerUserId);

    /** 员工离职交接时将被交接人名下的进行中询盘批量转给接收人。 */
    int reassignActiveByOwner(
            long fromUserId,
            long targetUserId,
            Long targetDeptId,
            long operator,
            Instant now);
}
