package com.codecodify.crm.core.modules.customer.profile.domain.repository;

import com.codecodify.crm.core.modules.customer.profile.domain.model.Customer;

import java.time.Instant;
import java.util.Optional;

/**
 * 客户聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface CustomerRepository {

    /** 按主键加行锁读取未删除客户。 */
    Optional<Customer> lockById(long id);

    /** 插入新建客户并返回雪花 ID。 */
    long create(Customer customer, long operator, Instant now);

    /** 按变更字段集更新客户（经行级数据权限校验），无有效行时返回 false。 */
    boolean update(Customer customer, long operator, Instant now);

    /** 供系统内部接口回写客户成交状态与跟进时刻（调用方须先持有该行锁）。 */
    boolean updateSystemState(Customer customer, long operator, Instant now);

    /** 逻辑删除客户并写入删除审计，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /**
     * 公海抢单/分配条件更新：仅当客户仍处于公海（owner_user_id IS NULL 且未删除）时更新归属并返回 true，
     * 防止高并发下多人重复领取同一公海客户。
     */
    boolean claimFromPoolConditionally(long customerId, long ownerUserId, Long deptId,
                                       Instant ownerTime, long operator, Instant updateTime);

    /** 将客户退回或自动回收进公海，更新 pre_owner_user_id、pool_entered_time 与 pool_reason。 */
    boolean putBackToPool(Customer customer, long operator, Instant now);

    /** 更新私海客户锁定状态。 */
    boolean updateLockStatus(Customer customer, long operator, Instant now);

    /** 统计指定负责人名下未删除私海客户数（includeDealt 为 false 时仅统计未成交客户）。 */
    long countActivePrivateByOwner(long ownerUserId, boolean includeDealt);

    /** 统计指定负责人名下已锁定的未删除私海客户数。 */
    long countActiveLockedByOwner(long ownerUserId);

    /** 私海客户转移负责人并解除原负责人的锁定状态（调用方已持有该客户行锁并完成转移权限校验）。 */
    boolean transferOwner(Customer customer, long operator, Instant now);

    /** 更新客户合并后的主客户补齐字段、等级与成交状态（调用方已按 ID 升序持有主从客户行锁并完成合并权限校验）。 */
    boolean updateMergedTarget(Customer target, long operator, Instant now);
}
