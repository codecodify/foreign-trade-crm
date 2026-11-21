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
}
