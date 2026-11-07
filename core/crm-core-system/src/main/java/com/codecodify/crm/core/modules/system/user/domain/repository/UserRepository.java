package com.codecodify.crm.core.modules.system.user.domain.repository;

import com.codecodify.crm.core.modules.system.user.domain.model.User;

import java.time.Instant;
import java.util.Optional;

/** 用户写入与一致性契约；调用方在应用事务内使用，不暴露 ORM 类型。 */
public interface UserRepository {

    /** 加行锁当前读未删除目标；用于更新、改密、状态与删除前的目标锁定。 */
    Optional<User> lockById(long id);

    /** 插入新用户并返回数据库分配的雪花 ID，写入创建及更新审计。 */
    long create(User user, long operator, Instant now);

    /** 只更新聚合的本次变更及更新审计；未命中有效行返回 false。 */
    boolean update(User user, long operator, Instant now);

    /** 同一 SQL 写删除标记及更新审计；时刻须已截断至毫秒。 */
    boolean delete(long id, long operator, Instant now);
}
