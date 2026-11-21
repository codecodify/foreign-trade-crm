package com.codecodify.crm.core.modules.customer.profile.domain.repository;

import com.codecodify.crm.core.modules.customer.profile.domain.model.Contact;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * 客户联系人聚合写仓储接口，仅面向领域模型与基础类型。
 */
public interface ContactRepository {

    /** 按主键加行锁读取未删除联系人。 */
    Optional<Contact> lockById(long id);

    /** 插入新建联系人并返回雪花 ID。 */
    long create(Contact contact, long operator, Instant now);

    /** 按变更字段集更新联系人，无有效行时返回 false。 */
    boolean update(Contact contact, long operator, Instant now);

    /** 逻辑删除联系人并写入删除审计，无有效行时返回 false。 */
    boolean delete(long id, long operator, Instant now);

    /** 加锁检查指定客户下是否存在未删除联系人（供删除客户前置校验与首个联系人自动设主联系人使用）。 */
    boolean existsActiveByCustomerIdForUpdate(long customerId);

    /** 按创建时间与 ID 升序加行锁读取指定客户名下的全部未删除联系人。 */
    List<Contact> lockActiveByCustomerId(long customerId);

    /** 将被合并源客户名下的全部未删除联系人迁移至保留主客户（clearSourcePrimary 为 true 时置 primary_contact = false）。 */
    int migrateContactsToTargetCustomer(
            long sourceCustomerId,
            long targetCustomerId,
            boolean clearSourcePrimary,
            long operator,
            Instant now);
}
